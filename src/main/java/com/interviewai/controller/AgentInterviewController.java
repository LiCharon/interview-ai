package com.interviewai.controller;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.Result;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AgentChatResponse;
import com.interviewai.service.AgentInterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.util.Map;

/**
 * Agent 模式面试控制器 — Subagent 三 Agent 协同（Orchestrator 调度 / Interviewer 出题 / Evaluator 评分）
 * <p>
 * 与 Pipeline 模式（InterviewController）的区别：
 * - Pipeline: 前端驱动（调 /start → /answer → /finish）
 * - Agent:   AI 驱动（调 /agent/start → /agent/{id}/chat[/stream]，Java 状态机控制调度）
 */
@Slf4j
@RestController
@RequestMapping("/api/interview/agent")
@Tag(name = "Agent面试", description = "AI Agent 自主面试 — Subagent 三 Agent 协同")
public class AgentInterviewController {

    @Resource
    private AgentInterviewService agentInterviewService;

    @PostMapping("/start")
    @Operation(summary = "开始Agent面试", description = "创建Agent模式面试，AI自主控制面试节奏")
    @RateLimit(key = "agent_start", count = 10, time = 1)
    public Result<AgentChatResponse> startAgent(HttpServletRequest request,
                                                 @Valid @RequestBody InterviewStartRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        AgentChatResponse resp = agentInterviewService.startAgentInterview(userId, req);
        return Result.success(resp);
    }

    @PostMapping("/{recordId}/chat")
    @Operation(summary = "Agent面试对话", description = "发送用户回答，AI自主决策下一步（评分/追问/出新题/结束）。传 {\"message\": \"__resume__\"} 可恢复中断的会话")
    @RateLimit(key = "agent_chat", count = 30, time = 1, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    public Result<AgentChatResponse> agentChat(HttpServletRequest request,
                                                @PathVariable Long recordId,
                                                @RequestBody Map<String, String> body) {
        Long userId = (Long) request.getAttribute("userId");
        String message = body.get("message");
        if (message == null || message.isBlank()) {
            return Result.fail(400, "消息不能为空");
        }
        AgentChatResponse resp = agentInterviewService.agentChat(userId, recordId, message);
        return Result.success(resp);
    }

    @PostMapping("/{recordId}/chat/stream")
    @Operation(summary = "Agent面试对话（SSE流式）",
            description = "发送用户回答，AI 逐条推送消息（评分完成→出题/追问/结束），延迟人感大降。事件：message(ChatMessageVO JSON) → status({status,totalScore}) → 完成")
    @RateLimit(key = "agent_chat", count = 30, time = 1, timeUnit = java.util.concurrent.TimeUnit.MINUTES)
    public SseEmitter agentChatStream(HttpServletRequest request,
                                       HttpServletResponse response,
                                       @PathVariable Long recordId,
                                       @RequestBody Map<String, String> body) {
        Long userId = (Long) request.getAttribute("userId");
        String message = body.get("message");
        // 关键：缓冲区设为 0，确保每个 SSE 事件立即推送，不被 Tomcat 8KB 缓冲合并
        response.setBufferSize(0);
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache, no-transform");
        return agentInterviewService.streamAgentChat(userId, recordId, message);
    }

    @PostMapping("/{recordId}/abort")
    @Operation(summary = "中止Agent面试", description = "用户主动中止面试，计算已有评分后直接结束（不调LLM）")
    @RateLimit(key = "agent_abort", count = 10, time = 1)
    public Result<AgentChatResponse> abortInterview(HttpServletRequest request,
                                                     @PathVariable Long recordId) {
        Long userId = (Long) request.getAttribute("userId");
        AgentChatResponse resp = agentInterviewService.abortAgentInterview(userId, recordId);
        return Result.success(resp);
    }
}
