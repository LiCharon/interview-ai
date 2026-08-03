package com.interviewai.service;

import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AgentChatResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Agent 模式面试服务 — Subagent 三 Agent 协同控制面试流程
 */
public interface AgentInterviewService {

    /**
     * 创建 Agent 面试并返回第一轮对话
     *
     * @param userId  用户ID
     * @param request 面试配置（position/company/difficulty/jd/resume等）
     * @return 含 recordId 和首条 AI 消息
     */
    AgentChatResponse startAgentInterview(Long userId, InterviewStartRequest request);

    /**
     * 发送用户消息，AI 自主决策下一步（出题/评分/追问/结束）
     *
     * @param userId      用户ID
     * @param recordId    面试记录ID
     * @param userMessage 用户输入的消息（回答文本），传 "__resume__" 恢复会话
     * @return 本轮 AI 的响应消息
     */
    AgentChatResponse agentChat(Long userId, Long recordId, String userMessage);

    /**
     * 流式 Agent 对话（SSE）— 每轮产出逐条推送（评分完成 / 出题 / 追问 / 结束）
     * <p>
     * 事件：message(单条 ChatMessageVO JSON) → status({status,totalScore}) → 完成；失败发 error
     *
     * @param userId      用户ID
     * @param recordId    面试记录ID
     * @param userMessage 用户输入的消息（回答文本），传 "__resume__" 恢复会话
     * @return SSE 发射器
     */
    SseEmitter streamAgentChat(Long userId, Long recordId, String userMessage);

    /**
     * 中止 Agent 面试 — 计算已有评分后直接结束，不调 LLM
     *
     * @param userId   用户ID
     * @param recordId 面试记录ID
     * @return 包含平均分和结束消息
     */
    AgentChatResponse abortAgentInterview(Long userId, Long recordId);
}
