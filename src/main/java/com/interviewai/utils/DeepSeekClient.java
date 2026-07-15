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

import java.util.HashMap;
import java.util.Map;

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

        try {
            HttpResponse response = HttpRequest.post(url)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .body(JSONUtil.toJsonStr(body))
                    .timeout(timeout)
                    .execute();

            if (response.getStatus() != 200) {
                String errorBody = response.body();
                log.error("DeepSeek API 返回错误: status={}, body={}", response.getStatus(), errorBody);
                // 尝试从响应中提取具体错误信息
                String errorMsg = "AI服务返回错误，状态码: " + response.getStatus();
                try {
                    JSONObject errorJson = JSONUtil.parseObj(errorBody);
                    JSONObject err = errorJson.getJSONObject("error");
                    if (err != null && err.getStr("message") != null) {
                        errorMsg = err.getStr("message");
                    }
                } catch (Exception ignored) {}
                throw new BusinessException(ResultCode.AI_ERROR, errorMsg);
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
