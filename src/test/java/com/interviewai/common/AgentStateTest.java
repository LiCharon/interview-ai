package com.interviewai.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Agent 状态机单元测试
 *
 * 验证状态跳转白名单的完整性：合法路径放行，非法路径拦截。
 */
@DisplayName("AgentState 状态机")
class AgentStateTest {

    @Nested
    @DisplayName("合法跳转")
    class LegalTransitions {

        @Test
        @DisplayName("AWAITING_ANSWER → EVALUATING：用户提交回答后进入评分")
        void awaitingAnswerToEvaluating() {
            assertTrue(AgentState.AWAITING_ANSWER.canTransitionTo(AgentState.EVALUATING));
        }

        @Test
        @DisplayName("EVALUATING → AWAITING_DECISION：评分完成后进入决策")
        void evaluatingToAwaitingDecision() {
            assertTrue(AgentState.EVALUATING.canTransitionTo(AgentState.AWAITING_DECISION));
        }

        @Test
        @DisplayName("AWAITING_DECISION → AWAITING_ANSWER：Orchestrator 决定出下一题/追问")
        void awaitingDecisionToAwaitingAnswer() {
            assertTrue(AgentState.AWAITING_DECISION.canTransitionTo(AgentState.AWAITING_ANSWER));
        }

        @Test
        @DisplayName("AWAITING_DECISION → COMPLETED：Orchestrator 决定结束面试")
        void awaitingDecisionToCompleted() {
            assertTrue(AgentState.AWAITING_DECISION.canTransitionTo(AgentState.COMPLETED));
        }
    }

    @Nested
    @DisplayName("非法跳转")
    class IllegalTransitions {

        @Test
        @DisplayName("COMPLETED 是终态，任何跳转应被拒绝")
        void completedCannotTransition() {
            for (AgentState target : AgentState.values()) {
                assertFalse(AgentState.COMPLETED.canTransitionTo(target),
                        "COMPLETED 不应能跳转到 " + target);
            }
        }

        @Test
        @DisplayName("AWAITING_ANSWER 不能跳过评分直接决策或完成")
        void awaitingAnswerSkipEvaluation() {
            assertFalse(AgentState.AWAITING_ANSWER.canTransitionTo(AgentState.AWAITING_DECISION));
            assertFalse(AgentState.AWAITING_ANSWER.canTransitionTo(AgentState.COMPLETED));
        }

        @Test
        @DisplayName("EVALUATING 不能跳回 AWAITING_ANSWER 或直接完成")
        void evaluatingSkipDecision() {
            assertFalse(AgentState.EVALUATING.canTransitionTo(AgentState.AWAITING_ANSWER));
            assertFalse(AgentState.EVALUATING.canTransitionTo(AgentState.COMPLETED));
        }

        @Test
        @DisplayName("AWAITING_DECISION 不能跳回 EVALUATING")
        void awaitingDecisionBackToEvaluating() {
            assertFalse(AgentState.AWAITING_DECISION.canTransitionTo(AgentState.EVALUATING));
        }
    }
}
