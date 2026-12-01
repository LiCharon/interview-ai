package com.interviewai.service.impl;

import com.interviewai.common.BusinessException;
import com.interviewai.common.JdSource;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.entity.JobPosition;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.CatalogService;
import com.interviewai.utils.DeepSeekClient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * C3 事务边界防回归测试（Agent 模式）
 * <p>
 * 契约：AI 调用（一轮最多 3 次 LLM = 最坏 180s）不得包在数据库事务里。
 * 另验证：同步版 agentChat 去事务后，中途失败会触发僵尸状态恢复（与 SSE 版一致）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("C3 事务边界：Agent 模式 AI 调用不得包在事务里")
class AgentInterviewServiceTxBoundaryTest {

    @Mock
    private InterviewRecordMapper recordMapper;
    @Mock
    private InterviewQuestionMapper questionMapper;
    @Mock
    private DeepSeekClient deepSeekClient;
    @Mock
    private AiService aiService;

    @Mock
    private CatalogService catalogService;

    @InjectMocks
    private AgentInterviewServiceImpl service;

    @BeforeAll
    static void initMybatisPlusTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                InterviewRecord.class);
    }

    @Test
    @DisplayName("startAgentInterview 无事务（Interviewer 出第一题在事务外）")
    void startAgentInterviewAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(AgentInterviewServiceImpl.class.getDeclaredMethod(
                "startAgentInterview", Long.class, InterviewStartRequest.class));
    }

    @Test
    @DisplayName("agentChat 无事务（一轮 3 次 LLM 在事务外）")
    void agentChatAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(AgentInterviewServiceImpl.class.getDeclaredMethod(
                "agentChat", Long.class, Long.class, String.class));
    }

    @Test
    @DisplayName("agentChat 失败后自动恢复僵尸状态（去事务的补偿机制）")
    void agentChatFailureTriggersRecovery() {
        InterviewRecord record = new InterviewRecord();
        record.setId(1L);
        record.setUserId(1L);
        record.setStatus("IN_PROGRESS");
        record.setMode("AGENT");
        record.setAgentState("AWAITING_ANSWER");
        record.setQuestionCount(0);

        when(recordMapper.selectById(1L)).thenReturn(record);
        // transitionState 的 CAS 更新成功
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1);
        when(questionMapper.selectList(any())).thenReturn(List.of());
        // 评分阶段 AI 抛异常（模拟一轮中途失败）
        when(deepSeekClient.chat(anyString(), anyString(), anyDouble()))
                .thenThrow(new RuntimeException("AI 调用失败"));

        assertThrows(RuntimeException.class, () -> service.agentChat(1L, 1L, "我的回答"));

        // 失败后必须触发 recoverZombieState（CAS 条件更新 EVALUATING → AWAITING_ANSWER）
        verify(recordMapper, atLeastOnce()).update(nullable(InterviewRecord.class), any());
    }

    @Test
    @DisplayName("目录岗位的 Agent 面试拒绝未确认的生成 JD")
    void startWithUnconfirmedGeneratedJdFailsBeforeCallingAi() {
        JobPosition position = new JobPosition();
        position.setCode("JAVA_BACKEND");
        position.setName("Java 后端");
        when(catalogService.requireEnabledPosition("JAVA_BACKEND")).thenReturn(position);
        InterviewStartRequest request = new InterviewStartRequest();
        request.setPositionCode("JAVA_BACKEND");
        request.setJdContent(JdSource.MARK + "岗位要求");

        assertThrows(BusinessException.class, () -> service.startAgentInterview(1L, request));

        verifyNoInteractions(deepSeekClient, recordMapper, questionMapper);
    }

    private void assertNoTransactional(Method method) {
        assertNull(method.getAnnotation(Transactional.class),
                method.getName() + " 不得带 @Transactional：AI 调用期间会长时间占用数据库连接（连接池耗尽全站排队）");
    }
}
