package com.interviewai.common;

/**
 * Agent 面试显式状态机
 * <p>
 * 替换原来藏在代码流程里的隐式状态，让面试可以安全中断和恢复：
 * <pre>
 * AWAITING_ANSWER → EVALUATING → AWAITING_DECISION → AWAITING_ANSWER  (循环)
 *                                                 → COMPLETED          (终态)
 * </pre>
 */
public enum AgentState {

    /** 等待用户回答（AI 已出题） */
    AWAITING_ANSWER,
    /** 正在评分中（调 Evaluator API） */
    EVALUATING,
    /** 评分完成，Orchestrator 正在决策下一步 */
    AWAITING_DECISION,
    /** 面试已结束（终态，不可跳转） */
    COMPLETED;

    /**
     * 合法跳转白名单 — 非法跳转直接拒绝，不依赖 LLM 判断
     */
    public boolean canTransitionTo(AgentState target) {
        switch (this) {
            case AWAITING_ANSWER:
                return target == EVALUATING;
            case EVALUATING:
                return target == AWAITING_DECISION;
            case AWAITING_DECISION:
                return target == AWAITING_ANSWER || target == COMPLETED;
            case COMPLETED:
                return false; // 终态
            default:
                return false;
        }
    }
}
