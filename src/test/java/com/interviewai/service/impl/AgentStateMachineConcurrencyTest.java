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
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;

/**
 * B1 状态机并发竞态验证（问题复现 + 修复验收）
 * <p>
 * 复现：状态跳转是无条件整行更新（updateById），不校验"数据库当前状态 == 预期前置状态"。
 * 两个请求同时通过白名单校验后都会执行评分/出题，状态与对话历史互相覆盖。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Agent 状态机并发竞态（B1）")
class AgentStateMachineConcurrencyTest {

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

    /**
     * LambdaUpdateWrapper 依赖 MyBatis-Plus 的 TableInfo 缓存（生产由启动初始化），
     * 单元测试无 Spring 上下文，需手动初始化实体元数据才能解析 Lambda 列名。
     */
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
        record.setAgentState("AWAITING_ANSWER");
        record.setQuestionCount(0);

        // 全流程 LLM 返回：Evaluator 评分 → Orchestrator 决策 → Interviewer 出题
        String evalJson = "{\"total_score\":80,\"correctness\":8,\"depth\":8,\"expression\":8,"
                + "\"feedback\":\"good\",\"supplement\":\"\","
                + "\"follow_up_assessment\":{\"suggestion\":\"none\"}}";
        String orchestratorJson = "{\"action\":\"NEXT_QUESTION\",\"reason\":\"r\"}";
        String interviewerJson = "{\"question\":\"q2\",\"question_type\":\"TECH_BASIC\","
                + "\"expected_points\":[\"a\",\"b\"]}";
        // 每轮 3 次调用（评分→决策→出题），Test1 跑两轮 → 6 个 stub
        when(deepSeekClient.chat(anyString(), anyString(), anyDouble()))
                .thenReturn(evalJson, orchestratorJson, interviewerJson,
                        evalJson, orchestratorJson, interviewerJson);
        when(questionMapper.selectList(any())).thenReturn(List.of());
        when(questionMapper.insert(any())).thenReturn(1);
        when(questionMapper.updateById(any())).thenReturn(1);
        when(recordMapper.selectById(1L)).thenReturn(record);
    }

    @Test
    @DisplayName("回归：串行两次提交都应成功（CAS 修复不得误伤正常提交）")
    void doubleSubmitBothPass() {
        // 抢锁修复后：一轮完成状态回到 AWAITING_ANSWER，下一轮正常提交应继续放行
        // nullable() 匹配 transitionState 的 update(null, wrapper)（实体为空，仅条件更新）
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1);

        assertDoesNotThrow(() -> service.agentChat(1L, 1L, "第一个回答"));
        assertDoesNotThrow(() -> service.agentChat(1L, 1L, "第二个回答"));
    }

    @Test
    @DisplayName("修复验收：数据库状态已被抢先更新时，第二次提交应被拒绝（2012）")
    void secondSubmitRejectedWhenStateChanged() {
        // 模拟 DB 条件更新语义：第一次成功，第二次条件不匹配（状态已被抢先改走）
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1, 0);

        BusinessException e = assertThrows(BusinessException.class,
                () -> service.agentChat(1L, 1L, "回答"));
        assertEquals(2012, e.getCode());
    }
}
