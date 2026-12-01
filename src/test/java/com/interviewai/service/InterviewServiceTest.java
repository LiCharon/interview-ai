package com.interviewai.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.common.BusinessException;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.entity.QuestionBank;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.mapper.QuestionBankMapper;
import com.interviewai.service.impl.InterviewServiceImpl;
import com.interviewai.vo.InterviewDetailVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * InterviewService 单元测试 — 面试状态机核心不变量
 * <p>
 * 每个测试验证状态转换不会产生脏数据。面试生命周期是：创建→作答→结束→查看，
 * 任一环节的状态判断错误都会导致答题丢失、分数错算或越权访问。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InterviewService")
class InterviewServiceTest {

    @Mock
    private InterviewRecordMapper recordMapper;
    @Mock
    private InterviewQuestionMapper questionMapper;
    @Mock
    private AiService aiService;
    @Mock
    private QuestionBankMapper questionBankMapper;
    @Mock
    private TransactionTemplate transactionTemplate;

    @InjectMocks
    private InterviewServiceImpl interviewService;

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 999L;
    private static final Long RECORD_ID = 100L;
    private static final Long QUESTION_ID = 200L;

    @Test
    void focusedPracticePassesTopicToQuestionGenerationAndPersistsIt() {
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<Object> callback = inv.getArgument(0);
            return callback.doInTransaction(null);
        });
        JSONArray questions = new JSONArray().put(new JSONObject()
                .set("question", "怎样保证缓存一致性？").set("type", "SCENARIO")
                .set("expectedPoints", new JSONArray().put("更新顺序")));
        when(aiService.generateQuestions(eq("Java"), isNull(), eq("MEDIUM"), eq("DAILY_INTERN"), eq(5),
                isNull(), eq("JD"), eq("简历"), eq("JAVA_BACKEND"), isNull(), eq("缓存一致性")))
                .thenReturn(questions);
        InterviewStartRequest request = new InterviewStartRequest();
        request.setPosition("Java");
        request.setPositionCode("JAVA_BACKEND");
        request.setDifficulty("MEDIUM");
        request.setJobType("DAILY_INTERN");
        request.setQuestionCount(5);
        request.setJdContent("JD");
        request.setResumeContent("简历");
        request.setPracticeTopic(" 缓存一致性 ");

        interviewService.startInterview(USER_ID, request);

        ArgumentCaptor<InterviewRecord> persisted = ArgumentCaptor.forClass(InterviewRecord.class);
        verify(recordMapper).updateById(persisted.capture());
        assertThat(persisted.getValue().getExamProfileSnapshot()).contains("\"practiceTopic\":\"缓存一致性\"");
    }

    @Test
    void reportOnlyDisplaysStoredDimensionScoresAndKeepsDecimalPrecision() {
        InterviewRecord record = new InterviewRecord();
        record.setId(RECORD_ID);
        record.setUserId(USER_ID);
        record.setMode("PIPELINE");
        record.setExamProfileSnapshot("{\"practiceTopic\":\"缓存一致性\"}");
        InterviewQuestion scenario = new InterviewQuestion();
        scenario.setScoreProfile("JAVA_BACKEND:SCENARIO");
        scenario.setScoreBreakdown("{\"decomposition\":23.5,\"tradeoff\":0,\"referenceBasis\":\"资料1\"}");
        InterviewQuestion legacy = new InterviewQuestion();
        legacy.setScoreBreakdown("{\"correctness\":12,\"expression\":\"未保存\"}");
        when(recordMapper.selectById(RECORD_ID)).thenReturn(record);
        when(questionMapper.selectList(any())).thenReturn(List.of(scenario, legacy));

        InterviewDetailVO detail = interviewService.getInterviewDetail(USER_ID, RECORD_ID);
        assertThat(detail.getMode()).isEqualTo("PIPELINE");
        assertThat(detail.getPracticeTopic()).isEqualTo("缓存一致性");
        InterviewDetailVO.QuestionDetailVO question = detail.getQuestions().get(0);
        assertThat(question.getReferenceBasis()).isEqualTo("资料1");
        assertThat(question.getScoreProfile()).isEqualTo("JAVA_BACKEND:SCENARIO");
        assertThat(question.getDimensions()).extracting(InterviewDetailVO.ReportDimensionScore::getKey)
                .containsExactly("decomposition", "tradeoff");
        assertThat(question.getDimensions()).extracting(InterviewDetailVO.ReportDimensionScore::getScore)
                .containsExactly(new BigDecimal("23.5"), BigDecimal.ZERO);
        assertThat(detail.getQuestions().get(1).getDimensions())
                .extracting(InterviewDetailVO.ReportDimensionScore::getKey).containsExactly("correctness");
    }

    @Test
    void savesExactlyThePublicReferenceUsedForScoringInTheReport() {
        InterviewRecord record = new InterviewRecord();
        record.setId(RECORD_ID);
        record.setUserId(USER_ID);
        record.setStatus("IN_PROGRESS");
        InterviewQuestion question = new InterviewQuestion();
        question.setId(QUESTION_ID);
        question.setRecordId(RECORD_ID);
        question.setBankId(8L);
        question.setQuestion("怎样防止请求重复执行？");
        QuestionBank bank = new QuestionBank();
        bank.setStatus("PUBLISHED");
        bank.setReferenceMaterial("使用唯一约束防止副作用重复发生。");
        String reference = "资料1：使用唯一约束防止副作用重复发生。";

        when(recordMapper.selectById(RECORD_ID)).thenReturn(record);
        when(questionMapper.selectById(QUESTION_ID)).thenReturn(question);
        when(questionBankMapper.selectById(8L)).thenReturn(bank);
        when(aiService.scoreAnswer(question.getQuestion(), null, "使用幂等键", null, reference))
                .thenReturn(new JSONObject().set("totalScore", 81).set("referenceBasis", "资料1"));
        when(questionMapper.selectList(any())).thenReturn(List.of(question));

        interviewService.submitAnswer(USER_ID, RECORD_ID, QUESTION_ID, "使用幂等键");

        assertThat(JSONUtil.parseObj(question.getScoreBreakdown()).getStr("referenceDigest")).isEqualTo(reference);
        assertThat(interviewService.getInterviewDetail(USER_ID, RECORD_ID).getQuestions().get(0).getReferenceDigest())
                .isEqualTo(reference);
    }

    // ==================== 答题状态机 ====================

    @Nested
    @DisplayName("submitAnswer — 答题状态守卫")
    class SubmitAnswerGuards {

        private InterviewRecord inProgressRecord;
        private InterviewQuestion unansweredQuestion;

        @BeforeEach
        void setUp() {
            inProgressRecord = new InterviewRecord();
            inProgressRecord.setId(RECORD_ID);
            inProgressRecord.setUserId(USER_ID);
            inProgressRecord.setStatus("IN_PROGRESS");

            unansweredQuestion = new InterviewQuestion();
            unansweredQuestion.setId(QUESTION_ID);
            unansweredQuestion.setRecordId(RECORD_ID);
            unansweredQuestion.setQuestion("Redis 缓存穿透怎么处理？");
            unansweredQuestion.setExpectedPoints("[\"布隆过滤器\"]");
            unansweredQuestion.setUserAnswer(null);
        }

        @Test
        @DisplayName("已完成面试拒绝答题→防止完成后补答篡改分数：COMPLETED 状态的记录"
                + "如果允许继续提交，用户可以在看完报告后回头修改答案，"
                + "导致最终分数与报告不一致")
        void rejectsAnswerOnCompletedInterview() {
            inProgressRecord.setStatus("COMPLETED");
            when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);

            assertThatThrownBy(() -> interviewService.submitAnswer(
                    USER_ID, RECORD_ID, QUESTION_ID, "我的回答..."))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已结束");
        }

        @Test
        @DisplayName("已答题目拒绝重复提交→防止覆盖原答案：question.userAnswer != null 时"
                + "再次提交会覆盖原评分、反馈和时间戳，"
                + "用户丢失第一次回答的记录且不可恢复")
        void rejectsDuplicateAnswerOnSameQuestion() {
            unansweredQuestion.setUserAnswer("第一次的回答");
            when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);
            when(questionMapper.selectById(QUESTION_ID)).thenReturn(unansweredQuestion);

            assertThatThrownBy(() -> interviewService.submitAnswer(
                    USER_ID, RECORD_ID, QUESTION_ID, "第二次的回答"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已作答");
        }

        @Test
        @DisplayName("他人的面试记录拒绝作答→防止越权：userId 不匹配时禁止提交，"
                + "否则用户 A 可以向用户 B 的面试中插入答案")
        void rejectsAnswerOnOtherUsersInterview() {
            when(recordMapper.selectById(RECORD_ID)).thenReturn(inProgressRecord);

            assertThatThrownBy(() -> interviewService.submitAnswer(
                    OTHER_USER_ID, RECORD_ID, QUESTION_ID, "越权回答"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("无权访问");
        }
    }

    // ==================== 结束面试 ====================

    @Nested
    @DisplayName("finishInterview — 结束面试与均分计算")
    class FinishInterview {

        @Test
        @DisplayName("已完成的面试拒绝再次结束→防止报告被覆盖：第二次 finish 会重新生成报告、"
                + "重新计算均分并覆盖已完成的记录，用户丢失第一份报告")
        void rejectsDuplicateFinish() {
            InterviewRecord completed = new InterviewRecord();
            completed.setId(RECORD_ID);
            completed.setUserId(USER_ID);
            completed.setStatus("COMPLETED");
            when(recordMapper.selectById(RECORD_ID)).thenReturn(completed);

            assertThatThrownBy(() -> interviewService.finishInterview(USER_ID, RECORD_ID))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("已结束");
        }

        @Test
        @DisplayName("无任何回答时均分为 0→防止除零：如果所有题都未作答，answeredCount=0，"
                + "totalScore.divide(0) 会抛 ArithmeticException 导致面试无法结束。"
                + "当前守卫 `answeredCount > 0 ? divide : BigDecimal.ZERO` 防止了此崩溃")
        void averageScoreIsZeroWhenNoAnswersSubmitted() {
            InterviewRecord record = new InterviewRecord();
            record.setId(RECORD_ID);
            record.setUserId(USER_ID);
            record.setStatus("IN_PROGRESS");
            record.setPosition("Java");
            record.setCompany("字节");
            record.setDifficulty("MEDIUM");
            record.setJobType("DAILY_INTERN");

            InterviewQuestion unanswered = new InterviewQuestion();
            unanswered.setId(QUESTION_ID);
            unanswered.setRecordId(RECORD_ID);
            unanswered.setQuestion("Q1");
            unanswered.setQuestionOrder(1);
            unanswered.setUserAnswer(null);
            unanswered.setScore(null);

            when(recordMapper.selectById(RECORD_ID)).thenReturn(record);
            when(questionMapper.selectList(any())).thenReturn(List.of(unanswered));
            when(aiService.generateReport(anyString(), anyString(), anyString(),
                    anyString(), anyString())).thenReturn("报告内容");

            interviewService.finishInterview(USER_ID, RECORD_ID);

            ArgumentCaptor<InterviewRecord> captor = ArgumentCaptor.forClass(InterviewRecord.class);
            verify(recordMapper).updateById(captor.capture());
            assertThat(captor.getValue().getAvgScore())
                    .isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("部分作答时均分只计算已答题→防止未答题拉低均分：3 题中 2 题作答，"
                + "均分应为 (80+90)/2=85 而非 (80+90+0)/3=56.67")
        void averageScoreExcludesUnansweredQuestions() {
            InterviewRecord record = new InterviewRecord();
            record.setId(RECORD_ID);
            record.setUserId(USER_ID);
            record.setStatus("IN_PROGRESS");
            record.setPosition("Java");
            record.setCompany("字节");
            record.setDifficulty("MEDIUM");
            record.setJobType("DAILY_INTERN");

            InterviewQuestion answered1 = new InterviewQuestion();
            answered1.setId(201L);
            answered1.setRecordId(RECORD_ID);
            answered1.setQuestion("Q1");
            answered1.setQuestionOrder(1);
            answered1.setUserAnswer("A1");
            answered1.setScore(new BigDecimal("80"));
            answered1.setFeedback("不错");

            InterviewQuestion unanswered = new InterviewQuestion();
            unanswered.setId(202L);
            unanswered.setRecordId(RECORD_ID);
            unanswered.setQuestion("Q2");
            unanswered.setQuestionOrder(2);
            unanswered.setUserAnswer(null);
            unanswered.setScore(null);

            InterviewQuestion answered3 = new InterviewQuestion();
            answered3.setId(203L);
            answered3.setRecordId(RECORD_ID);
            answered3.setQuestion("Q3");
            answered3.setQuestionOrder(3);
            answered3.setUserAnswer("A3");
            answered3.setScore(new BigDecimal("90"));
            answered3.setFeedback("很好");

            when(recordMapper.selectById(RECORD_ID)).thenReturn(record);
            when(questionMapper.selectList(any()))
                    .thenReturn(List.of(answered1, unanswered, answered3));
            when(aiService.generateReport(anyString(), anyString(), anyString(),
                    anyString(), anyString())).thenReturn("报告");

            interviewService.finishInterview(USER_ID, RECORD_ID);

            ArgumentCaptor<InterviewRecord> captor = ArgumentCaptor.forClass(InterviewRecord.class);
            verify(recordMapper).updateById(captor.capture());
            assertThat(captor.getValue().getAvgScore())
                    .isEqualByComparingTo(new BigDecimal("85.00"));
        }
    }

    // ==================== 开始面试 ====================

    @Nested
    @DisplayName("startInterview — 创建面试")
    class StartInterview {

        @BeforeEach
        void setUp() {
            // C 批重构：落库阶段走编程式事务（TransactionTemplate），单测中让它直接执行写逻辑
            when(transactionTemplate.execute(any())).thenAnswer(inv -> {
                TransactionCallback<Object> callback = inv.getArgument(0);
                return callback.doInTransaction(null);
            });
        }

        @Test
        @DisplayName("AI 出题成功→创建记录和题目：验证面试记录和题目都被正确持久化，"
                + "recordId 关联正确、questionOrder 从 1 递增")
        void createsRecordAndQuestionsWithCorrectOrder() {
            JSONArray aiQuestions = new JSONArray();
            JSONObject q1 = new JSONObject();
            q1.set("question", "Q1");
            q1.set("type", "BEHAVIOR");
            q1.set("expectedPoints", new JSONArray().put("P1").put("P2"));
            aiQuestions.add(q1);

            JSONObject q2 = new JSONObject();
            q2.set("question", "Q2");
            q2.set("type", "JD_GAP");
            q2.set("expectedPoints", new JSONArray().put("P3"));
            aiQuestions.add(q2);

            when(aiService.generateQuestions(anyString(), anyString(), anyString(),
                    anyString(), anyInt(), any(), anyString(), anyString(), any(), any(), isNull()))
                    .thenReturn(aiQuestions);

            InterviewStartRequest request = new InterviewStartRequest();
            request.setPosition("Java");
            request.setCompany("字节");
            request.setDifficulty("MEDIUM");
            request.setJobType("DAILY_INTERN");
            request.setQuestionCount(3);
            request.setJdContent("JD...");
            request.setResumeContent("简历...");

            InterviewStartResponse response = interviewService.startInterview(USER_ID, request);

            ArgumentCaptor<InterviewRecord> recordCaptor =
                    ArgumentCaptor.forClass(InterviewRecord.class);
            verify(recordMapper).insert(recordCaptor.capture());
            assertThat(recordCaptor.getValue().getUserId()).isEqualTo(USER_ID);
            assertThat(recordCaptor.getValue().getQuestionCount()).isEqualTo(2);
            assertThat(recordCaptor.getValue().getStatus()).isEqualTo("IN_PROGRESS");

            ArgumentCaptor<InterviewQuestion> questionCaptor =
                    ArgumentCaptor.forClass(InterviewQuestion.class);
            verify(questionMapper, times(2)).insert(questionCaptor.capture());
            List<InterviewQuestion> inserted = questionCaptor.getAllValues();
            assertThat(inserted.get(0).getQuestionOrder()).isEqualTo(1);
            assertThat(inserted.get(1).getQuestionOrder()).isEqualTo(2);
            assertThat(inserted.get(0).getExpectedPoints()).isNotEmpty();

            assertThat(response.getQuestions()).hasSize(2);
        }
    }
}
