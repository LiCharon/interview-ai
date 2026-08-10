package com.interviewai.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.interviewai.common.BusinessException;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AiService;
import com.interviewai.utils.DeepSeekClient;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * B2 僵尸状态恢复验证
 * <p>
 * 复现：SSE 流式版异步线程非事务，AI 评分/决策中途失败后状态永久卡
 * EVALUATING/AWAITING_DECISION，validateAgentChat 只放行 AWAITING_ANSWER，
 * 且 __resume__ 也被状态校验拦截 → 面试永久卡死，只能放弃。
 * 修复：__resume__ 放行僵尸状态并自动恢复；SSE 异常后自动回退。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Agent 僵尸状态恢复（B2）")
class AgentZombieRecoveryTest {

    @Mock
    private InterviewRecordMapper recordMapper;
    @Mock
    private InterviewQuestionMapper questionMapper;
    @Mock
    private DeepSeekClient deepSeekClient;
    @Mock
    private AiService aiService;

    @InjectMocks
    private AgentInterviewServiceImpl service;

    private InterviewRecord record;

    @BeforeAll
    static void initMybatisPlusTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                InterviewRecord.class);
    }

    @BeforeEach
    void setUp() {
        record = new InterviewRecord();
        record.setId(1L);
        record.setUserId(1L);
        record.setStatus("IN_PROGRESS");
        record.setMode("AGENT");
        when(recordMapper.selectById(1L)).thenReturn(record);
        // lenient：resume 路径才查题目，"拒绝"路径在状态校验即抛出，用不到此 stub
        lenient().when(questionMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    @DisplayName("修复验收：状态卡 EVALUATING 时 __resume__ 应放行并恢复为可回答")
    void resumeFromEvaluatingZombieRecovers() {
        record.setAgentState("EVALUATING");
        // 恢复的 CAS 更新成功
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1);

        // 修复前：validateAgentChat 抛"状态不允许"→ assertDoesNotThrow 失败（红）
        // 修复后：走恢复 + 返回 resume 响应（绿）
        assertDoesNotThrow(() -> service.agentChat(1L, 1L, "__resume__"));
    }

    @Test
    @DisplayName("修复验收：状态卡 AWAITING_DECISION 时 __resume__ 同样可恢复")
    void resumeFromAwaitingDecisionZombieRecovers() {
        record.setAgentState("AWAITING_DECISION");
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1);

        assertDoesNotThrow(() -> service.agentChat(1L, 1L, "__resume__"));
    }

    @Test
    @DisplayName("回归：已结束的面试 __resume__ 仍被拒绝（2003）")
    void resumeFromCompletedStillRejected() {
        record.setAgentState("COMPLETED");
        record.setStatus("COMPLETED");

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.agentChat(1L, 1L, "__resume__"));
        assertEquals(2003, e.getCode());
    }

    @Test
    @DisplayName("回归：僵尸状态下普通提交（非 __resume__）仍被拒绝")
    void normalSubmitInZombieStateStillRejected() {
        record.setAgentState("EVALUATING");

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.agentChat(1L, 1L, "普通回答"));
        assertEquals(400, e.getCode());
        // 不允许跳过校验直接走评分流程
        verify(recordMapper, never()).update(nullable(InterviewRecord.class), any());
    }
}
