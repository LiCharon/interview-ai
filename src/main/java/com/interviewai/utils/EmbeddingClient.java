package com.interviewai.utils;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 硅基流动 Embedding API 客户端 — 文本转向量
 * <p>
 * 硅基流动兼容 OpenAI 格式：
 * POST {baseUrl}/v1/embeddings
 * 模型 bge-large-zh-v1.5：1024 维，中文优化，永久免费
 */
@Slf4j
@Component
public class EmbeddingClient {

    @Value("${siliconflow.api-key}")
    private String apiKey;

    @Value("${siliconflow.base-url}")
    private String baseUrl;

    @Value("${siliconflow.embedding-model}")
    private String model;

    /**
     * 将文本转为向量
     * <p>
     * BAAI/bge-m3 限制 8192 tokens，绝大多数笔记全文可容纳。
     * 仅对超长文本做截断保护。
     *
     * @param text 输入文本
     * @return 1024 维浮点数组
     */
    @CircuitBreaker(name = "siliconflowApi", fallbackMethod = "embedFallback")
    public float[] embed(String text) {
        // bge-m3 max 8192 tokens（≈ 6000 中文字），截断保安全
        String truncated = text;
        if (text.length() > 6000) {
            truncated = text.substring(0, 6000);
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("input", truncated);
        body.put("encoding_format", "float");

        String url = baseUrl + "/v1/embeddings";

        log.info("Embedding API 调用: model={}, textLength={}", model, text.length());

        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(body))
                .timeout(30000)
                .execute()) {

            if (response.getStatus() != 200) {
                String errorBody = response.body();
                log.error("Embedding API 返回错误: status={}, body={}", response.getStatus(), errorBody);
                throw new BusinessException(ResultCode.KNOWLEDGE_EMBEDDING_ERROR);
            }

            JSONObject jsonResponse = JSONUtil.parseObj(response.body());
            JSONArray data = jsonResponse.getJSONArray("data");
            if (data == null || data.isEmpty()) {
                log.error("Embedding API 返回为空: {}", response.body());
                throw new BusinessException(ResultCode.KNOWLEDGE_EMBEDDING_ERROR);
            }

            JSONArray embeddingArr = data.getJSONObject(0).getJSONArray("embedding");
            if (embeddingArr == null || embeddingArr.isEmpty()) {
                log.error("Embedding API 返回无 embedding 字段: {}", response.body());
                throw new BusinessException(ResultCode.KNOWLEDGE_EMBEDDING_ERROR);
            }

            float[] result = new float[embeddingArr.size()];
            for (int i = 0; i < embeddingArr.size(); i++) {
                result[i] = embeddingArr.getFloat(i).floatValue();
            }

            log.info("Embedding API 调用成功: dimensions={}", result.length);
            return result;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Embedding API 调用异常", e);
            throw new BusinessException(ResultCode.KNOWLEDGE_EMBEDDING_ERROR);
        }
    }

    /**
     * embed() 熔断降级 — 返回空数组，由调用方处理
     */
    @SuppressWarnings("unused")
    private float[] embedFallback(String text, Throwable t) {
        log.warn("Embedding API 熔断降级: {}", t.getMessage());
        throw new BusinessException(ResultCode.KNOWLEDGE_EMBEDDING_ERROR,
                "向量生成服务暂时不可用，请稍后重试");
    }
}
