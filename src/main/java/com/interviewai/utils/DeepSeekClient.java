package com.interviewai.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * DeepSeek API 客户端 — HTTP 调用封装
 * <p>
 * DeepSeek API 兼容 OpenAI 格式：
 * POST {baseUrl}/v1/chat/completions
 * Authorization: Bearer {apiKey}
 */
@Slf4j
@Component
public class DeepSeekClient {

    @Value("${deepseek.api-key}")
    private String apiKey;

    @Value("${deepseek.base-url}")
    private String baseUrl;

    @Value("${deepseek.model:deepseek-chat}")
    private String model;

    @Value("${deepseek.timeout:60000}")
    private int timeout;

    /**
     * 发送消息到 DeepSeek，要求返回 JSON 格式
     *
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @return AI 返回的文本（预期为 JSON 字符串）
     */
    public String chat(String systemPrompt, String userPrompt) {
        return chat(systemPrompt, userPrompt, 0.7);
    }

    /**
     * 发送消息到 DeepSeek
     *
     * @param systemPrompt  系统提示词
     * @param userPrompt    用户提示词
     * @param temperature   温度 (0-2, 越低越确定)
     * @return AI 返回的文本
     */
    public String chat(String systemPrompt, String userPrompt, double temperature) {
        Map<String, Object> body = new HashMap<>();

        // 设置模型
        body.put("model", model);

        // 构建消息
        JSONArray messages = new JSONArray();
        JSONObject systemMsg = new JSONObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", systemPrompt);
        messages.add(systemMsg);

        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", userPrompt);
        messages.add(userMsg);

        body.put("messages", messages);
        body.put("temperature", temperature);

        String url = baseUrl + "/v1/chat/completions";

        log.info("DeepSeek API 调用: model={}, promptLength={}", model, userPrompt.length());

        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(body))
                .timeout(timeout)
                .execute()) {

            if (response.getStatus() != 200) {
                String errorBody = response.body();
                log.error("DeepSeek API 返回错误: status={}, body={}", response.getStatus(), errorBody);
                // 不将上游错误消息转发给客户端，避免信息泄露
                throw new BusinessException(ResultCode.AI_ERROR);
            }

            String responseBody = response.body();
            JSONObject jsonResponse = JSONUtil.parseObj(responseBody);
            JSONArray choices = jsonResponse.getJSONArray("choices");

            if (choices == null || choices.isEmpty()) {
                log.error("DeepSeek API 返回为空: {}", responseBody);
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR);
            }

            String content = choices.getJSONObject(0)
                    .getJSONObject("message")
                    .getStr("content");

            log.info("DeepSeek API 调用成功: responseLength={}", content != null ? content.length() : 0);
            return content;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("DeepSeek API 调用异常", e);
            throw new BusinessException(ResultCode.AI_TIMEOUT, "AI服务调用超时或网络异常");
        }
    }

    /**
     * 流式调用 DeepSeek API — 边生成边推送
     * <p>
     * DeepSeek 兼容 OpenAI 的 SSE 流式格式：
     * data: {"choices":[{"delta":{"content":"文"}}]}
     * data: {"choices":[{"delta":{"content":"本"}}]}
     * ...
     * data: [DONE]
     * <p>
     * 每收到一个 token 就调用 onChunk 回调，前端可以逐字渲染。
     *
     * @param systemPrompt 系统提示词
     * @param userPrompt   用户提示词
     * @param temperature  温度 (0-2)
     * @param onChunk      每收到一段文字就触发一次
     * @return 完整的 AI 回复文本
     */
    public String chatStream(String systemPrompt, String userPrompt, double temperature,
                             Consumer<String> onChunk) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("stream", true);  // 开启流式

        JSONArray messages = new JSONArray();
        JSONObject systemMsg = new JSONObject();
        systemMsg.put("role", "system");
        systemMsg.put("content", systemPrompt);
        messages.add(systemMsg);

        JSONObject userMsg = new JSONObject();
        userMsg.put("role", "user");
        userMsg.put("content", userPrompt);
        messages.add(userMsg);

        body.put("messages", messages);
        body.put("temperature", temperature);

        String url = baseUrl + "/v1/chat/completions";
        log.info("DeepSeek 流式调用: model={}, promptLength={}", model, userPrompt.length());

        StringBuilder fullContent = new StringBuilder();

        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .body(JSONUtil.toJsonStr(body))
                .timeout(timeout)
                .execute()) {

            if (response.getStatus() != 200) {
                String errorBody = response.body();
                log.error("DeepSeek 流式 API 返回错误: status={}, body={}", response.getStatus(), errorBody);
                throw new BusinessException(ResultCode.AI_ERROR);
            }

            // 逐行读取 SSE 流
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.bodyStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // SSE 格式：每行以 "data: " 开头，空行表示一个事件结束
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6).trim();

                        // 结束标记
                        if ("[DONE]".equals(data)) {
                            log.info("DeepSeek 流式调用完成: totalLength={}", fullContent.length());
                            break;
                        }

                        try {
                            JSONObject chunk = JSONUtil.parseObj(data);
                            JSONArray choices = chunk.getJSONArray("choices");
                            if (choices != null && !choices.isEmpty()) {
                                JSONObject delta = choices.getJSONObject(0)
                                        .getJSONObject("delta");
                                if (delta != null) {
                                    String content = delta.getStr("content");
                                    if (content != null && !content.isEmpty()) {
                                        fullContent.append(content);
                                        onChunk.accept(content);  // 推送给调用方
                                    }
                                }
                            }
                        } catch (Exception e) {
                            // 个别 chunk 解析失败不影响整体（可能是非标准字段）
                            log.debug("SSE chunk 解析跳过: {}", data);
                        }
                    }
                }
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("DeepSeek 流式调用异常", e);
            throw new BusinessException(ResultCode.AI_TIMEOUT, "AI服务调用超时或网络异常");
        }

        return fullContent.toString();
    }

    /**
     * 带 Function Calling 的多轮对话调用。
     * <p>
     * 与 {@link #chat} 的区别：
     * - messages 是完整的多轮历史（含 system/user/assistant/tool 角色）
     * - 请求体中携带 tools 定义，AI 可选择调用工具
     * - 返回值含 content（可选）和 toolCalls（可选）
     *
     * @param messages     多轮对话消息列表，每条含 role + content（+ tool_calls / tool_call_id）
     * @param tools        工具定义列表（OpenAI Function Calling 格式）
     * @param temperature  温度 0-2
     * @return ToolCallResponse，包含 AI 的文字回复和/或工具调用
     */
    public ToolCallResponse chatWithTools(List<Map<String, Object>> messages,
                                          List<Map<String, Object>> tools,
                                          double temperature) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("tools", tools);
        body.put("temperature", temperature);

        String url = baseUrl + "/v1/chat/completions";
        log.info("DeepSeek chatWithTools: model={}, messagesCount={}, toolsCount={}",
                model, messages.size(), tools.size());

        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(body))
                .timeout(timeout)
                .execute()) {

            if (response.getStatus() != 200) {
                String errorBody = response.body();
                log.error("DeepSeek chatWithTools 返回错误: status={}, body={}", response.getStatus(), errorBody);
                throw new BusinessException(ResultCode.AI_ERROR);
            }

            String responseBody = response.body();
            JSONObject jsonResponse = JSONUtil.parseObj(responseBody);
            JSONArray choices = jsonResponse.getJSONArray("choices");

            if (choices == null || choices.isEmpty()) {
                log.error("DeepSeek chatWithTools 返回为空: {}", responseBody);
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR);
            }

            JSONObject message = choices.getJSONObject(0).getJSONObject("message");
            String finishReason = choices.getJSONObject(0).getStr("finish_reason");
            String content = message.getStr("content");

            // 解析 tool_calls
            List<ToolCall> toolCalls = new ArrayList<>();
            JSONArray rawToolCalls = message.getJSONArray("tool_calls");
            if (rawToolCalls != null && !rawToolCalls.isEmpty()) {
                for (int i = 0; i < rawToolCalls.size(); i++) {
                    JSONObject tc = rawToolCalls.getJSONObject(i);
                    ToolCall call = new ToolCall();
                    call.setId(tc.getStr("id"));
                    JSONObject func = tc.getJSONObject("function");
                    call.setName(func.getStr("name"));
                    call.setArguments(func.getStr("arguments"));
                    toolCalls.add(call);
                }
                log.info("DeepSeek chatWithTools 完成: toolCalls={}, finishReason={}",
                        toolCalls.stream().map(ToolCall::getName).toArray(), finishReason);
            } else {
                log.info("DeepSeek chatWithTools 完成: contentLength={}, finishReason={}",
                        content != null ? content.length() : 0, finishReason);
            }

            return new ToolCallResponse(content, toolCalls, finishReason);

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("DeepSeek chatWithTools 调用异常", e);
            throw new BusinessException(ResultCode.AI_TIMEOUT, "AI服务调用超时或网络异常");
        }
    }

    // ========== 内部类 ==========

    /**
     * Function Calling 响应封装
     */
    public static class ToolCallResponse {
        private final String content;
        private final List<ToolCall> toolCalls;
        private final String finishReason;

        public ToolCallResponse(String content, List<ToolCall> toolCalls, String finishReason) {
            this.content = content;
            this.toolCalls = toolCalls;
            this.finishReason = finishReason;
        }

        public String getContent() { return content; }
        public List<ToolCall> getToolCalls() { return toolCalls; }
        public String getFinishReason() { return finishReason; }
        public boolean hasToolCalls() { return toolCalls != null && !toolCalls.isEmpty(); }
    }

    /**
     * 单个工具调用
     */
    public static class ToolCall {
        private String id;
        private String name;
        private String arguments;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getArguments() { return arguments; }
        public void setArguments(String arguments) { this.arguments = arguments; }
    }

    /**
     * 清理 AI 返回的 JSON（去除可能的 markdown 代码块标记）
     */
    public static String cleanJson(String aiResponse) {
        if (StrUtil.isBlank(aiResponse)) {
            return aiResponse;
        }
        String cleaned = aiResponse.trim();
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substring(7);
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substring(3);
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substring(0, cleaned.length() - 3);
        }
        return cleaned.trim();
    }
}
