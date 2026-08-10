package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.SemanticCacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 语义缓存服务实现 — Redis Hash 存储 + O(n) 内存余弦
 * <p>
 * 存储结构：
 * - key   = semanticCache:{userId}（按用户分 key → 天然隔离，无跨用户泄漏）
 * - field = MD5(query)（定长，超长 query 不撑爆 field；同 query 覆盖旧条目）
 * - value = JSON {query, answer, sources, vector, createdAt}（vector 为 JSON 数组字符串，与
 *   MySQL 中 knowledge_chunk.embedding 同格式，复用 EmbeddingService 解析）
 * <p>
 * 命中判定：读该用户全部缓存项，逐条算余弦取最高分（个人量级几百条毫秒级；
 * 缓存 query 上万条才需要 ANN 索引——与"向量存 MySQL 不引 pgvector"同一取舍）。
 * <p>
 * 失效：TTL 7 天兜底防无限膨胀；主失效 = 笔记增删改时 clearUserCache（简单版全清）。
 */
@Slf4j
@Service
public class SemanticCacheServiceImpl implements SemanticCacheService {

    /** 语义缓存 key 前缀：semanticCache:{userId} */
    private static final String CACHE_KEY_PREFIX = "semanticCache:";

    /** 精确缓存（hybridSearch）key 模式：清缓存时一并清（内容同属知识库检索结果） */
    private static final String EXACT_CACHE_PATTERN = "hybridSearch::*";

    /** 兜底 TTL：7 天（防缓存无限膨胀；笔记增删改全清才是主失效） */
    private static final Duration CACHE_TTL = Duration.ofDays(7);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private EmbeddingService embeddingService;

    @Override
    public SemanticCacheEntry lookup(String query, Long userId) {
        String key = cacheKey(userId);
        HashOperations<String, String, String> hashOps = stringRedisTemplate.opsForHash();
        Map<String, String> entries = hashOps.entries(key);
        if (entries.isEmpty()) {
            return null;
        }

        // 在线检索本来就调 embedding（免费），此处复用同一向量做语义匹配，无额外成本
        float[] queryEmbedding = embeddingService.embed(query);

        // 逐条余弦取最高分；bestScore 初值 = 阈值 → 低于阈值不命中（宁严勿松）
        String bestField = null;
        double bestScore = HIT_THRESHOLD;
        for (Map.Entry<String, String> e : entries.entrySet()) {
            String vectorJson = JSONUtil.parseObj(e.getValue()).getStr("vector");
            float[] cachedVector = vectorJson == null ? null : embeddingService.parseEmbedding(vectorJson);
            if (cachedVector == null) {
                continue; // 损坏/格式异常条目跳过，不影响其他条目
            }
            double score = embeddingService.cosineSimilarity(queryEmbedding, cachedVector);
            if (score >= bestScore) {
                bestScore = score;
                bestField = e.getKey();
            }
        }

        if (bestField == null) {
            log.debug("语义缓存未命中: query={}, 最高相似度低于阈值 {}", query, HIT_THRESHOLD);
            return null;
        }

        JSONObject cached = JSONUtil.parseObj(entries.get(bestField));
        SemanticCacheEntry hit = new SemanticCacheEntry(
                cached.getStr("query"),
                cached.getStr("answer"),
                parseSources(cached.getStr("sources")));
        log.info("语义缓存命中: query={}, 复用历史回答[{}], 相似度={}",
                query, hit.getQuery(), Math.round(bestScore * 10000.0) / 10000.0);
        return hit;
    }

    @Override
    public void save(String query, String answer, List<Map<String, Object>> sources, Long userId) {
        if (answer == null || answer.trim().isEmpty()) {
            log.warn("语义缓存跳过写入: 回答为空, query={}", query);
            return;
        }
        String key = cacheKey(userId);
        float[] queryEmbedding = embeddingService.embed(query);

        Map<String, Object> value = new HashMap<>();
        value.put("query", query);
        value.put("answer", answer);
        value.put("sources", JSONUtil.toJsonStr(sources));
        value.put("vector", embeddingService.serializeEmbedding(queryEmbedding));
        value.put("createdAt", LocalDateTime.now().toString());

        String field = md5(query);
        stringRedisTemplate.opsForHash().put(key, field, JSONUtil.toJsonStr(value));
        stringRedisTemplate.expire(key, CACHE_TTL);
        log.info("语义缓存写入: query={}, 回答长度={}, sources={}篇", query, answer.length(), sources.size());
    }

    @Override
    public void clearUserCache(Long userId) {
        String key = cacheKey(userId);
        // 1) 语义缓存：直接删该用户的 Hash
        stringRedisTemplate.delete(key);
        // 2) 精确缓存（hybridSearch）：key 含 userId 的 MD5 无法按用户精确删 → 简单版全清（量小，毫秒级）
        Set<String> exactKeys = stringRedisTemplate.keys(EXACT_CACHE_PATTERN);
        if (exactKeys != null && !exactKeys.isEmpty()) {
            stringRedisTemplate.delete(exactKeys);
            log.info("检索缓存失效: userId={}, 清除精确缓存 {} 条", userId, exactKeys.size());
        }
        log.info("检索缓存失效: userId={}, 语义缓存已清", userId);
    }

    // ==================== 私有方法 ====================

    private String cacheKey(Long userId) {
        return CACHE_KEY_PREFIX + userId;
    }

    private String md5(String text) {
        return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
    }

    /** sources 存的是 JSON 数组字符串（JSONUtil.toJsonStr），解析回 List<Map> */
    private List<Map<String, Object>> parseSources(String sourcesJson) {
        List<Map<String, Object>> sources = new ArrayList<>();
        if (sourcesJson == null || sourcesJson.isEmpty()) {
            return sources;
        }
        JSONArray arr = JSONUtil.parseArray(sourcesJson);
        for (int i = 0; i < arr.size(); i++) {
            sources.add(arr.getJSONObject(i)); // JSONObject implements Map<String,Object>
        }
        return sources;
    }
}
