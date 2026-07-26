package com.interviewai.utils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 硅基流动 Reranker API 客户端 — 交叉编码器精排
 * <p>
 * API: POST {baseUrl}/v1/rerank
 * 模型: BAAI/bge-reranker-v2-m3
 * <p>
 * Reranker 对每对 (query, document) 独立打分，比向量余弦相似度更精准，
 * 但速度较慢（需要把每对都送入模型计算），所以只对混合召回的 Top-N 结果做精排。
 * <p>
 * 归一化: sigmoid + k=3 归一化，将原始 relevance_score 映射到 [0,1]
 */
@Slf4j
@Component
public class RerankerClient {

    @Value("${siliconflow.api-key}")
    private String apiKey;

    @Value("${siliconflow.base-url}")
    private String baseUrl;

    @Value("${siliconflow.reranker-model:BAAI/bge-reranker-v2-m3}")
    private String model;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * 对候选文档重排序
     *
     * @param query      用户查询
     * @param documents  候选文档 (id → content)
     * @param topN       返回前 N 条
     * @return 按 rerank 分数降序排列的文档 ID 列表
     */
    public List<ScoredDoc> rerank(String query, Map<Long, String> documents, int topN) {
        if (documents == null || documents.isEmpty()) {
            return Collections.emptyList();
        }
        if (topN <= 0) {
            log.warn("Reranker 收到非法 topN={}, fallback 为 5", topN);
            topN = 5;
        }

        // 构建请求体
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("query", query);

        List<String> docContents = new ArrayList<>();
        List<Long> docIds = new ArrayList<>();
        for (Map.Entry<Long, String> entry : documents.entrySet()) {
            docContents.add(entry.getValue());
            docIds.add(entry.getKey());
        }
        body.put("documents", docContents);
        body.put("top_n", Math.min(topN, documents.size()));

        String url = baseUrl + "/v1/rerank";

        log.info("Reranker API 调用: model={}, queryLength={}, docCount={}, topN={}",
                model, query.length(), documents.size(), topN);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            JSONUtil.toJsonStr(body), StandardCharsets.UTF_8))
                    .timeout(Duration.ofSeconds(30))
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() != 200) {
                log.error("Reranker API 返回错误: status={}, body={}", response.statusCode(), response.body());
                // fallback: 按原顺序返回
                return fallback(docIds, topN);
            }

            JSONObject jsonResponse = JSONUtil.parseObj(response.body());
            JSONArray results = jsonResponse.getJSONArray("results");

            if (results == null || results.isEmpty()) {
                log.warn("Reranker API 返回空结果, 使用 fallback 排序");
                return fallback(docIds, topN);
            }

            // 收集原始分数
            List<ScoredDoc> scoredDocs = new ArrayList<>();
            for (int i = 0; i < results.size(); i++) {
                JSONObject item = results.getJSONObject(i);
                int index = item.getInt("index");
                double relevanceScore = item.getDouble("relevance_score");

                if (index >= 0 && index < docIds.size()) {
                    scoredDocs.add(new ScoredDoc(docIds.get(index), relevanceScore));
                }
            }

            // Sigmoid k=3 归一化: sigmoid(score / k)
            List<ScoredDoc> normalized = scoredDocs.stream()
                    .map(doc -> {
                        double raw = doc.relevanceScore;
                        double norm = 1.0 / (1.0 + Math.exp(-raw / 3.0));
                        return new ScoredDoc(doc.entryId, norm);
                    })
                    .sorted((a, b) -> Double.compare(b.relevanceScore, a.relevanceScore))
                    .collect(Collectors.toList());

            log.info("Reranker 完成: 输入{}条, 输出{}条", documents.size(), normalized.size());
            return normalized;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("Reranker API 调用异常", e);
            return fallback(docIds, topN);
        }
    }

    /**
     * 降级策略: 保持原顺序返回
     */
    private List<ScoredDoc> fallback(List<Long> docIds, int topN) {
        return docIds.stream()
                .limit(topN)
                .map(id -> new ScoredDoc(id, 0.5))
                .collect(Collectors.toList());
    }

    /**
     * 精排结果
     */
    public static class ScoredDoc {
        public final Long entryId;
        public final double relevanceScore;

        public ScoredDoc(Long entryId, double relevanceScore) {
            this.entryId = entryId;
            this.relevanceScore = relevanceScore;
        }
    }
}
