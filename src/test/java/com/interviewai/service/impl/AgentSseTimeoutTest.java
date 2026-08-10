package com.interviewai.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;

/**
 * B3 SSE 超时验证
 * <p>
 * 复现：SseEmitter(120s) 空闲超时 < Agent 一轮最坏 3 次 LLM 调用（每次最多 60s）= 180s，
 * 评分期间无任何 SSE 输出 → 连接先断，后台继续落库，前端收不到结果。
 * 修复：超时延长到 300s + 30s 心跳（comment 事件保活，前端天然忽略）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Agent SSE 超时与心跳（B3）")
class AgentSseTimeoutTest {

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

    @BeforeAll
    static void initMybatisPlusTableInfo() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                InterviewRecord.class);
    }

    @Test
    @DisplayName("SSE 超时必须覆盖一轮最坏 LLM 调用（3 × 60s + 余量 ≥ 270s）")
    void sseTimeoutCoversWorstCaseTurn() {
        assertTrue(AgentInterviewServiceImpl.SSE_TIMEOUT_MS >= 270_000L,
                "一轮最多 3 次 LLM 调用 × 单次 60s = 180s，超时须留足余量");
    }

    @Test
    @DisplayName("实际创建的 SseEmitter 使用延长后的超时（300s）")
    void sseEmitterTimeoutExtended() {
        InterviewRecord record = new InterviewRecord();
        record.setId(1L);
        record.setUserId(1L);
        record.setStatus("IN_PROGRESS");
        record.setMode("AGENT");
        record.setAgentState("AWAITING_ANSWER");
        when(recordMapper.selectById(1L)).thenReturn(record);
        // resume 路径：恢复僵尸状态的条件更新 + 查题目
        when(recordMapper.update(nullable(InterviewRecord.class), any())).thenReturn(1);
        when(questionMapper.selectList(any())).thenReturn(List.of());

        // __resume__ 同步返回 emitter（不启动异步线程），可安全断言超时参数
        SseEmitter emitter = service.streamAgentChat(1L, 1L, "__resume__");

        assertEquals(300_000L, emitter.getTimeout());
    }
}
