package com.interviewai.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Orchestrator 决策修正单元测试
 * <p>
 * 验证硬约束兜底逻辑（resolveAction）：最少题量 / 追问上限 / 总轮次上限由代码保证，
 * 不依赖 LLM 输出。
 */
@DisplayName("Orchestrator 决策修正")
class AgentDecisionTest {

    private static final int MIN_QUESTIONS_BEFORE_FINISH = 3;
    private static final int MAX_FOLLOW_UP_DEPTH = 2;
    private static final int MAX_TOTAL_ROUNDS = 8;

    @Test
    @DisplayName("FINISH 但题量不足 3 题：强制继续提问，防止只答 1-2 题就结束")
    void finishWithTooFewQuestionsForcesNextQuestion() {
        assertEquals("NEXT_QUESTION",
                AgentInterviewServiceImpl.resolveAction("FINISH", 2, 0),
                "只答了 2 题不应允许结束");
        assertEquals("NEXT_QUESTION",
                AgentInterviewServiceImpl.resolveAction("FINISH", 1, 1));
    }

    @Test
    @DisplayName("FINISH 且题量已达标：放行结束")
    void finishWithEnoughQuestionsAllowed() {
        assertEquals("FINISH",
                AgentInterviewServiceImpl.resolveAction("FINISH", MIN_QUESTIONS_BEFORE_FINISH, 0));
        assertEquals("FINISH",
                AgentInterviewServiceImpl.resolveAction("FINISH", 5, 2));
    }

    @Test
    @DisplayName("FOLLOW_UP 但追问已到 2 层上限：强制换下一题")
    void followUpAtMaxDepthForcesNextQuestion() {
        assertEquals("NEXT_QUESTION",
                AgentInterviewServiceImpl.resolveAction("FOLLOW_UP", 3, MAX_FOLLOW_UP_DEPTH),
                "追问已达 2 层仍要追问，应改为出下一题");
    }

    @Test
    @DisplayName("FOLLOW_UP 且未到上限：放行追问")
    void followUpWithinDepthAllowed() {
        assertEquals("FOLLOW_UP",
                AgentInterviewServiceImpl.resolveAction("FOLLOW_UP", 3, 0));
        assertEquals("FOLLOW_UP",
                AgentInterviewServiceImpl.resolveAction("FOLLOW_UP", 3, 1));
    }

    @Test
    @DisplayName("NEXT_QUESTION 但已达总轮次上限 8：强制结束")
    void nextQuestionAtMaxRoundsForcesFinish() {
        assertEquals("FINISH",
                AgentInterviewServiceImpl.resolveAction("NEXT_QUESTION", MAX_TOTAL_ROUNDS, 0));
        assertEquals("FINISH",
                AgentInterviewServiceImpl.resolveAction("NEXT_QUESTION", 9, 0));
    }

    @Test
    @DisplayName("NEXT_QUESTION 且未到轮次上限：放行出题")
    void nextQuestionWithinRoundsAllowed() {
        assertEquals("NEXT_QUESTION",
                AgentInterviewServiceImpl.resolveAction("NEXT_QUESTION", 3, 0));
        assertEquals("NEXT_QUESTION",
                AgentInterviewServiceImpl.resolveAction("NEXT_QUESTION", 7, 2));
    }

    @Test
    @DisplayName("未知动作：原样返回，由调用方兜底为结束")
    void unknownActionPassedThrough() {
        assertEquals("HOLD_ON",
                AgentInterviewServiceImpl.resolveAction("HOLD_ON", 5, 0));
    }
}
