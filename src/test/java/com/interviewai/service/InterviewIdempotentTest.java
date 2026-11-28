package com.interviewai.service;

import cn.hutool.json.JSONObject;
import com.interviewai.common.BusinessException;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.impl.InterviewServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 幂等锁单元测试 — 防连点重复计费
 * <p>
 * 场景：提交答案/结束面试按钮连点 → 同一面试记录同时进两个 AI 调用 → 重复计费。
 * 守卫：SETNX 幂等锁（key = idempotent:submit:{userId}:{recordId}），
 * 第一个请求拿锁，连点第二次被拒（REQUEST_IN_PROGRESS），AI 只计费一次。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InterviewIdempotent — 幂等锁防重复提交")
class InterviewIdempotentTest {

    @Mock
    private InterviewRecordMapper recordMapper;
    @Mock
    private InterviewQuestionMapper questionMapper;
    @Mock
    private AiService aiService;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private InterviewServiceImpl interviewService;

    private static final Long USER_ID = 1L;
    private static final Long RECORD_ID = 100L;
    private static final Long QUESTION_ID = 200L;
    private static final String LOCK_KEY = "idempotent:submit:1:100";

    private InterviewRecord inProgressRecord;
    private InterviewQuestion unansweredQuestion;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        inProgressRecord = new InterviewRecord();
        inProgressRecord.setId(RECORD_ID);
        inProgressRecord.setUserId(USER_ID);
        inProgressRecord.setStatus("IN_PROGRESS");
        inProgressRecord.setPosition("Java");
        inProgressRecord.setCompany("字节");
        inProgressRecord.setDifficulty("MEDIUM");
        inProgressRecord.setJobType("DAILY_INTERN");

        unansweredQuestion = new InterviewQuestion();
        unansweredQuestion.setId(QUESTION_ID);
        unansweredQuestion.setRecordId(RECORD_ID);
        unansweredQuestion.setQuestion("Redis 缓存穿透怎么处理？");
        unansweredQuestion.setExpectedPoints("[\"布隆过滤器\"]");
        unansweredQuestion.setUserAnswer(null);
    }

    private JSONObject scoreResult() {
        JSONObject json = new JSONObject();
        json.set("totalScore", 85);
        json.set("correctness", 80);
        json.set("depth", 85);
        json.set("expression", 90);
        json.set("feedback", "不错");
        json.set("supplement", "补充知识点");
        json.set("followUpQuestion", "null");
        return json;
    }

    // ==================== 正常路径 ====================

    @Test
    @DisplayName("第一次提交拿锁成功→正常评分，完成后锁释放（finally）")
    void firstSubmitAcquiresLockAndReleasesAfterCompletion() {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);
        when(questionMapper.selectById(QUESTION_ID)).thenReturn(unansweredQuestion);
        when(valueOperations.setIfAbsent(anyString(), any(), any())).thenReturn(true);
        when(aiService.scoreAnswer(anyString(), anyString(), anyString(), any(), any())).thenReturn(scoreResult());

        interviewService.submitAnswer(USER_ID, RECORD_ID, QUESTION_ID, "我的回答");

        // 锁在方法结束后释放，同一记录可继续下一题作答
        verify(redisTemplate).delete(LOCK_KEY);
    }

    @Test
    @DisplayName("AI 评分异常→锁仍释放（finally 保证），用户可重试而非等 60s TTL")
    void lockReleasedOnException() {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);
        when(questionMapper.selectById(QUESTION_ID)).thenReturn(unansweredQuestion);
        when(valueOperations.setIfAbsent(anyString(), any(), any())).thenReturn(true);
        when(aiService.scoreAnswer(anyString(), anyString(), anyString(), any(), any()))
                .thenThrow(new RuntimeException("AI 超时"));

        assertThatThrownBy(() -> interviewService.submitAnswer(
                USER_ID, RECORD_ID, QUESTION_ID, "回答"))
                .isInstanceOf(RuntimeException.class);

        verify(redisTemplate).delete(LOCK_KEY);
    }

    // ==================== 重复提交被拒 ====================

    @Test
    @DisplayName("连点第二次抢锁失败→拒绝提交，AI 不重复计费")
    void duplicateSubmitIsRejectedWithoutCallingAi() {
        when(valueOperations.setIfAbsent(anyString(), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> interviewService.submitAnswer(
                USER_ID, RECORD_ID, QUESTION_ID, "我的回答"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请勿重复提交");

        verify(aiService, never()).scoreAnswer(anyString(), anyString(), anyString(), any(), any());
        // 抢锁失败不释放锁（锁属于正在处理中的第一个请求）
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    @DisplayName("finishInterview 连点第二次→拒绝（报告生成也是 AI 计费入口）")
    void duplicateFinishIsRejected() {
        when(valueOperations.setIfAbsent(anyString(), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> interviewService.finishInterview(USER_ID, RECORD_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("请勿重复提交");

        verify(aiService, never()).generateReport(anyString(), anyString(), anyString(),
                anyString(), anyString());
    }

    // ==================== Redis 异常降级 ====================

    @Test
    @DisplayName("Redis 异常→fail-open 放行（宁可多调一次 AI 也不阻断主流程，与限流一致）")
    void redisFailureFailsOpen() {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);
        when(questionMapper.selectById(QUESTION_ID)).thenReturn(unansweredQuestion);
        when(valueOperations.setIfAbsent(anyString(), any(), any()))
                .thenThrow(new RuntimeException("Redis 连接失败"));
        when(aiService.scoreAnswer(anyString(), anyString(), anyString(), any(), any())).thenReturn(scoreResult());

        interviewService.submitAnswer(USER_ID, RECORD_ID, QUESTION_ID, "回答");

        verify(aiService).scoreAnswer(anyString(), anyString(), anyString(), any(), any());
    }

    // ==================== 并发 ====================

    @Test
    @DisplayName("并发提交两个请求→一个拿锁成功一个被拒，AI 只计费一次")
    void concurrentSubmitOnlyOneSucceeds() throws Exception {
        when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);
        when(questionMapper.selectById(QUESTION_ID)).thenReturn(unansweredQuestion);
        // AI 耗时模拟：让两个请求真正撞在同一时刻（第二个请求撞上锁）
        when(aiService.scoreAnswer(anyString(), anyString(), anyString(), any(), any())).thenAnswer(inv -> {
            Thread.sleep(100);
            return scoreResult();
        });
        // 模拟 Redis SETNX 原子语义：第一个成功，之后全部失败
        AtomicBoolean first = new AtomicBoolean(true);
        when(valueOperations.setIfAbsent(anyString(), any(), any()))
                .thenAnswer(inv -> first.compareAndSet(true, false));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        AtomicInteger success = new AtomicInteger(0);
        AtomicInteger rejected = new AtomicInteger(0);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                try {
                    interviewService.submitAnswer(USER_ID, RECORD_ID, QUESTION_ID, "回答");
                    success.incrementAndGet();
                } catch (BusinessException e) {
                    rejected.incrementAndGet();
                }
            }));
        }
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();

        assertThat(success.get()).isEqualTo(1);
        assertThat(rejected.get()).isEqualTo(1);
        // AI 只被调用一次 = 只计费一次
        verify(aiService, times(1)).scoreAnswer(anyString(), anyString(), anyString(), any(), any());
    }
}
