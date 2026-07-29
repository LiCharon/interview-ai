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

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.Map;

/**
 * Agent 模式面试控制器 — AI 通过 Function Calling 自主控制面试流程
 * <p>
 * 与 Pipeline 模式（InterviewController）的区别：
 * - Pipeline: 前端驱动（调 /start → /answer → /finish）
 * - Agent:   AI 驱动（调 /agent/start → /agent/{id}/chat，AI 决定何时出题/评分/结束）
 */
@Slf4j
@RestController
@RequestMapping("/api/interview/agent")
@Tag(name = "Agent面试", description = "AI Agent 自主面试 — Function Calling 驱动")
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
