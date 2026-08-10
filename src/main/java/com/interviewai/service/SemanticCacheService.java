package com.interviewai.service;

import java.util.List;
import java.util.Map;

/**
 * 语义缓存服务 — 知识库问答的第三层缓存（精确缓存之外）
 * <p>
 * 背景：开放问答问法多变（"java线程池" vs "java里线程池怎么用"），精确 key 命中率低，
 * 所以加语义层：query 转向量后与缓存的历史 query 向量比余弦，≥ 阈值复用当时的完整回答，
 * 命中一次省 1 次 LLM 改写 + 多次召回 + 1 次 Reranker + 1 次 AI 总结（全链路跳过）。
 * <p>
 * 成本账（用户确认 2026-08-10）：embedding 免费且在线检索本来就调，无额外 API 成本；
 * 内存余弦 O(n) 毫秒级（缓存 query 上万条才需 ANN 索引）；唯一真正的代价是误命中——
 * 语义相似 ≠ 结果相同，阈值宁严勿松：漏命中走全链路可接受，错命中返回旧答案不可接受。
 */
public interface SemanticCacheService {

    /** 命中阈值：余弦 ≥ 0.90 视为同一问题（初值，实测调参） */
    double HIT_THRESHOLD = 0.90;

    /**
     * 语义查找：query 向量与缓存历史 query 向量比余弦，最高分 ≥ 阈值返回缓存项
     *
     * @param query  用户问题
     * @param userId 用户ID（缓存按用户隔离）
     * @return 命中返回缓存项，否则 null
     */
    SemanticCacheEntry lookup(String query, Long userId);

    /**
     * 写入缓存：query 向量 + 完整回答 + 来源笔记（只存展示字段，不含正文）
     *
     * @param query   用户问题
     * @param answer  AI 完整回答（空则不写入，防止缓存错误兜底文案）
     * @param sources 来源笔记（id/title/similarityScore 等）
     * @param userId  用户ID
     */
    void save(String query, String answer, List<Map<String, Object>> sources, Long userId);

    /**
     * 清空用户检索缓存（笔记增删改后调用：内容变了，历史回答失效）
     * <p>
     * 简单版全清失效：单用户缓存量小，全清成本毫秒级；按 entry 精准失效是后续优化。
     *
     * @param userId 用户ID
     */
    void clearUserCache(Long userId);

    /** 缓存项：命中时直接返回给调用方 */
    class SemanticCacheEntry {
        private final String query;
        private final String answer;
        private final List<Map<String, Object>> sources;

        public SemanticCacheEntry(String query, String answer, List<Map<String, Object>> sources) {
            this.query = query;
            this.answer = answer;
            this.sources = sources;
        }

        public String getQuery() { return query; }
        public String getAnswer() { return answer; }
        public List<Map<String, Object>> getSources() { return sources; }
    }
}
