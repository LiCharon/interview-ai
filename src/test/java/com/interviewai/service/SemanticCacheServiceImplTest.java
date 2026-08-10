package com.interviewai.service;

import cn.hutool.json.JSONUtil;
import com.interviewai.service.impl.SemanticCacheServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 语义缓存单元测试 — 命中判定 / 阈值边界 / 写入 / 失效
 * <p>
 * 语义缓存的安全底线：阈值宁严勿松——错命中 = 返回过时回答（比漏命中走全链路严重得多）。
 * 每个测试编码一个方向性后果：
 * - 同义问题应命中（省 AI 调用）
 * - 近似但不同的问题不应命中（防旧答案误返回）
 * - 笔记增删改后缓存必须清空（防过时回答）
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("语义缓存 SemanticCacheService")
class SemanticCacheServiceImplTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private HashOperations<String, String, String> hashOperations;

    @Mock
    private EmbeddingService embeddingService;

    @InjectMocks
    private SemanticCacheServiceImpl semanticCacheService;

    @BeforeEach
    void setUp() {
        // opsForHash 是泛型方法，需显式类型参数，否则 Mockito 推断为 <Object,Object> 导致类型不匹配
        lenient().when(stringRedisTemplate.<String, String>opsForHash()).thenReturn(hashOperations);
    }

    /** 构造一条缓存项 JSON（与实现存储结构一致） */
    private String cachedValueJson(String query, String answer, String sourcesJson, String vectorJson) {
        Map<String, Object> value = new HashMap<>();
        value.put("query", query);
        value.put("answer", answer);
        value.put("sources", sourcesJson);
        value.put("vector", vectorJson);
        return JSONUtil.toJsonStr(value);
    }

    private String defaultSourcesJson() {
        return "[{\"id\":1,\"title\":\"Java线程池原理\",\"similarityScore\":0.87}]";
    }

    @Nested
    @DisplayName("命中判定 lookup")
    class Lookup {

        @Test
        @DisplayName("缓存为空 → 不命中（null）")
        void emptyCacheReturnsNull() {
            when(hashOperations.entries(anyString())).thenReturn(Collections.emptyMap());

            assertThat(semanticCacheService.lookup("java线程池", 1L)).isNull();
        }

        @Test
        @DisplayName("相似度 0.95 ≥ 0.90 → 命中，返回历史回答与来源")
        void highSimilarityHits() {
            when(hashOperations.entries(anyString())).thenReturn(Map.of(
                    "md5field", cachedValueJson("java线程池怎么用", "完整回答", defaultSourcesJson(), "[0.1,0.2,0.3,0.4]")));
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.parseEmbedding(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.cosineSimilarity(any(), any())).thenReturn(0.95);

            SemanticCacheService.SemanticCacheEntry hit = semanticCacheService.lookup("java里线程池怎么用", 1L);

            assertThat(hit).isNotNull();
            assertThat(hit.getQuery()).isEqualTo("java线程池怎么用");
            assertThat(hit.getAnswer()).isEqualTo("完整回答");
            assertThat(hit.getSources()).hasSize(1);
            assertThat(hit.getSources().get(0).get("title")).isEqualTo("Java线程池原理");
        }

        @Test
        @DisplayName("相似度 0.70 < 0.90 → 不命中（近似问题不能复用旧答案）")
        void lowSimilarityMisses() {
            when(hashOperations.entries(anyString())).thenReturn(Map.of(
                    "md5field", cachedValueJson("java线程池怎么用", "完整回答", defaultSourcesJson(), "[0.1,0.2,0.3,0.4]")));
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.parseEmbedding(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.cosineSimilarity(any(), any())).thenReturn(0.70);

            assertThat(semanticCacheService.lookup("java内存模型", 1L)).isNull();
        }

        @Test
        @DisplayName("阈值边界：恰好 0.90 → 命中；0.8999 → 不命中")
        void thresholdBoundary() {
            when(hashOperations.entries(anyString())).thenReturn(Map.of(
                    "md5field", cachedValueJson("q", "a", defaultSourcesJson(), "[0.1,0.2,0.3,0.4]")));
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.parseEmbedding(anyString())).thenReturn(new float[]{1, 1, 1, 1});

            when(embeddingService.cosineSimilarity(any(), any())).thenReturn(0.90);
            assertThat(semanticCacheService.lookup("q", 1L)).isNotNull();

            when(embeddingService.cosineSimilarity(any(), any())).thenReturn(0.8999);
            assertThat(semanticCacheService.lookup("q", 1L)).isNull();
        }

        @Test
        @DisplayName("多条缓存取最高相似度，只有 ≥ 阈值那条会被返回")
        void picksHighestScore() {
            Map<String, String> entries = new LinkedHashMap<>();
            entries.put("low", cachedValueJson("低分问题", "低分回答", defaultSourcesJson(), "[0.1,0.2,0.3,0.4]"));
            entries.put("high", cachedValueJson("高分问题", "高分回答", defaultSourcesJson(), "[0.1,0.2,0.3,0.4]"));
            when(hashOperations.entries(anyString())).thenReturn(entries);
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            when(embeddingService.parseEmbedding(anyString())).thenReturn(new float[]{1, 1, 1, 1});
            // LinkedHashMap 保序：第一次调用=low→0.60，第二次=high→0.91
            when(embeddingService.cosineSimilarity(any(), any())).thenReturn(0.60, 0.91);

            SemanticCacheService.SemanticCacheEntry hit = semanticCacheService.lookup("高分问题的同义问法", 1L);

            assertThat(hit).isNotNull();
            assertThat(hit.getAnswer()).isEqualTo("高分回答");
        }
    }

    @Nested
    @DisplayName("写入 save")
    class Save {

        private List<Map<String, Object>> sources() {
            Map<String, Object> s = new HashMap<>();
            s.put("id", 1L);
            s.put("title", "Java线程池原理");
            s.put("similarityScore", 0.87);
            return List.of(s);
        }

        @Test
        @DisplayName("写入用户缓存 Hash：key 含 userId，value 含完整回答，并设 7 天 TTL")
        void savesToUserHashWithTtl() {
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 2, 3, 4});
            when(embeddingService.serializeEmbedding(any())).thenReturn("[1.0,2.0,3.0,4.0]");

            semanticCacheService.save("java线程池怎么用", "完整回答", sources(), 1L);

            verify(hashOperations).put(eq("semanticCache:1"), anyString(),
                    org.mockito.ArgumentMatchers.contains("完整回答"));
            verify(stringRedisTemplate).expire(eq("semanticCache:1"), eq(Duration.ofDays(7)));
        }

        @Test
        @DisplayName("同 query 覆盖同 field（MD5 定长，不产生重复缓存项）")
        void sameQueryOverwritesSameField() {
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 2, 3, 4});
            when(embeddingService.serializeEmbedding(any())).thenReturn("[1.0,2.0,3.0,4.0]");

            semanticCacheService.save("java线程池", "回答一", sources(), 1L);
            semanticCacheService.save("java线程池", "回答二", sources(), 1L);

            verify(hashOperations, times(2)).put(eq("semanticCache:1"),
                    eq(org.springframework.util.DigestUtils.md5DigestAsHex(
                            "java线程池".getBytes(java.nio.charset.StandardCharsets.UTF_8))), anyString());
        }

        @Test
        @DisplayName("回答为空 → 跳过写入（不缓存错误兜底文案）")
        void emptyAnswerSkipsWrite() {
            semanticCacheService.save("q", "", sources(), 1L);

            verify(hashOperations, never()).put(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("不同用户写入不同 key（用户隔离，防跨用户泄漏）")
        void differentUserDifferentKey() {
            when(embeddingService.embed(anyString())).thenReturn(new float[]{1, 2, 3, 4});
            when(embeddingService.serializeEmbedding(any())).thenReturn("[1.0,2.0,3.0,4.0]");

            semanticCacheService.save("q", "a", sources(), 1L);
            semanticCacheService.save("q", "a", sources(), 2L);

            verify(hashOperations).put(eq("semanticCache:1"), anyString(), anyString());
            verify(hashOperations).put(eq("semanticCache:2"), anyString(), anyString());
        }
    }

    @Nested
    @DisplayName("失效 clearUserCache")
    class Clear {

        @Test
        @DisplayName("清语义缓存 key + 全部精确缓存（hybridSearch::*）")
        void clearsSemanticAndExactCaches() {
            when(stringRedisTemplate.keys("hybridSearch::*"))
                    .thenReturn(new HashSet<>(Arrays.asList("hybridSearch::aaa", "hybridSearch::bbb")));

            semanticCacheService.clearUserCache(1L);

            verify(stringRedisTemplate).delete("semanticCache:1");
            verify(stringRedisTemplate).delete(any(java.util.Collection.class));
        }

        @Test
        @DisplayName("无精确缓存 key 时只清语义缓存（不误删空集合）")
        void noExactKeysOnlyClearsSemantic() {
            when(stringRedisTemplate.keys("hybridSearch::*")).thenReturn(null);

            semanticCacheService.clearUserCache(1L);

            verify(stringRedisTemplate).delete("semanticCache:1");
            verify(stringRedisTemplate, never()).delete(any(java.util.Collection.class));
        }
    }
}
