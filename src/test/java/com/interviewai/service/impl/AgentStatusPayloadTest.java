package com.interviewai.service.impl;

import com.interviewai.entity.InterviewRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Agent SSE status 事件载荷构建 —— null 安全防回归测试。
 * <p>
 * 背景（验收发现 2026-08-11）：streamAgentChat 每轮结束用 {@code Map.of("status", ..., "totalScore", ...)}
 * 推送 status 事件。面试未结束时数据库 total_score 为 null，
 * 而 {@code Map.of} 禁止 null 值 → 每轮对话消息正常推送完、推 status 的瞬间 NPE，
 * 前端每轮必弹"AI 处理失败，请重试"（recoverZombieState 空转，流程能继续，极具迷惑性）。
 * <p>
 * 契约：
 * 1. totalScore 为 null（未结束）→ 不抛异常，载荷不含 totalScore 键
 *    （前端以 status.totalScore != null 判断是否展示"面试结束评分"，不能塞 0 替代 null）
 * 2. totalScore 非 null（已结束）→ 载荷含 totalScore
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Agent SSE status 载荷 null 安全")
class AgentStatusPayloadTest {

    /** 反射调用私有静态方法 buildStatusPayload */
    private Map<String, Object> buildStatusPayload(InterviewRecord record) throws Exception {
        Method m = AgentInterviewServiceImpl.class
                .getDeclaredMethod("buildStatusPayload", InterviewRecord.class);
        m.setAccessible(true);
        return (Map<String, Object>) m.invoke(null, record);
    }

    @Test
    @DisplayName("totalScore 为 null（面试未结束）：不抛异常且载荷不含 totalScore 键")
    void nullTotalScoreIsOmitted() throws Exception {
        InterviewRecord record = new InterviewRecord();
        record.setStatus("IN_PROGRESS");
        record.setTotalScore(null);

        Map<String, Object> payload = buildStatusPayload(record);

        assertEquals("IN_PROGRESS", payload.get("status"));
        assertFalse(payload.containsKey("totalScore"),
                "未结束时不得携带 totalScore（前端靠它判断是否展示结束评分，Map.of 遇 null 会 NPE）");
    }

    @Test
    @DisplayName("totalScore 非 null（面试已结束）：载荷含 totalScore")
    void nonNullTotalScoreIsKept() throws Exception {
        InterviewRecord record = new InterviewRecord();
        record.setStatus("COMPLETED");
        record.setTotalScore(new BigDecimal("86.5"));

        Map<String, Object> payload = buildStatusPayload(record);

        assertEquals("COMPLETED", payload.get("status"));
        assertTrue(payload.containsKey("totalScore"));
        assertEquals(new BigDecimal("86.5"), payload.get("totalScore"));
    }

    @Test
    @DisplayName("status 为 null 也能返回（不抛异常，字段原样透传）")
    void nullStatusIsPassedThrough() throws Exception {
        InterviewRecord record = new InterviewRecord();
        record.setStatus(null);
        record.setTotalScore(null);

        Map<String, Object> payload = buildStatusPayload(record);

        assertEquals(null, payload.get("status"));
        assertFalse(payload.containsKey("totalScore"));
    }
}
