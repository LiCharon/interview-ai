package com.interviewai.utils;

import com.interviewai.service.EmbeddingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 混合检索管道核心逻辑测试 — Bm25Index + EmbeddingService(余弦相似度) + Reranker(sigmoid)
 */
@DisplayName("混合检索管道")
class HybridSearchTest {

    // ==================== Sigmoid 归一化（Reranker 精排用） ====================

    @Nested
    @DisplayName("Reranker sigmoid k=3 归一化")
    class SigmoidNormalization {

        /**
         * sigmoid(score / k) = 1 / (1 + e^(-score/k)), k=3
         */
        private double sigmoidK3(double rawScore) {
            return 1.0 / (1.0 + Math.exp(-rawScore / 3.0));
        }

        @Test
        @DisplayName("原始分 0 → 归一化 ≈ 0.5（概率中心）")
        void zeroScoreMapsToCenter() {
            assertThat(sigmoidK3(0)).isCloseTo(0.5, within(0.01));
        }

        @Test
        @DisplayName("原始分正数 → 归一化 > 0.5，分数越高越接近 1")
        void positiveScoreAboveHalf() {
            assertThat(sigmoidK3(3)).isCloseTo(0.73, within(0.01));  // sigmoid(1) ≈ 0.73
            assertThat(sigmoidK3(6)).isCloseTo(0.88, within(0.01));  // sigmoid(2) ≈ 0.88
            assertThat(sigmoidK3(9)).isCloseTo(0.95, within(0.01));  // sigmoid(3) ≈ 0.95
        }

        @Test
        @DisplayName("原始分负数 → 归一化 < 0.5")
        void negativeScoreBelowHalf() {
            assertThat(sigmoidK3(-3)).isCloseTo(0.27, within(0.01));
            assertThat(sigmoidK3(-9)).isCloseTo(0.05, within(0.01));
        }

        @Test
        @DisplayName("归一化后保持原始排序不变（单调递增）")
        void preservesRanking() {
            double[] rawScores = {-5, -2, 0, 3, 8, 15};
            for (int i = 0; i < rawScores.length - 1; i++) {
                assertThat(sigmoidK3(rawScores[i]))
                        .isLessThan(sigmoidK3(rawScores[i + 1]));
            }
        }
    }

    // ==================== 管道聚合测试 ====================

    @Nested
    @DisplayName("BM25 + 向量合并去重")
    class MergeAndDedup {

        @Test
        @DisplayName("BM25 和向量都有结果时，合并后保留去重顺序")
        void bm25AndVectorMergePreservesOrder() {
            // 模拟 BM25 排好序的结果
            java.util.List<Long> bm25Ids = java.util.List.of(1L, 2L, 3L);
            // 模拟向量召回结果
            java.util.Set<Long> vectorIds = new java.util.LinkedHashSet<>(java.util.List.of(3L, 4L, 1L));

            // 合并：BM25 先（保持顺序），向量追加不重复的
            java.util.Set<Long> merged = new java.util.LinkedHashSet<>(bm25Ids);
            merged.addAll(vectorIds);

            // 期望：1,2,3 (from BM25), 4 (from vector, 3和1已存在)
            assertThat(merged).containsExactly(1L, 2L, 3L, 4L);
        }

        @Test
        @DisplayName("BM25 无结果时只用向量结果")
        void onlyVectorResultsWhenBm25Empty() {
            java.util.List<Long> bm25Ids = java.util.List.of();
            java.util.Set<Long> vectorIds = new java.util.LinkedHashSet<>(java.util.List.of(5L, 2L));

            java.util.Set<Long> merged = new java.util.LinkedHashSet<>(bm25Ids);
            merged.addAll(vectorIds);

            assertThat(merged).containsExactly(5L, 2L);
        }

        @Test
        @DisplayName("两路都为空返回空")
        void emptyWhenBothEmpty() {
            java.util.Set<Long> merged = new java.util.LinkedHashSet<>();
            assertThat(merged).isEmpty();
        }
    }

    // ==================== 余弦相似度排序验证 ====================

    @Nested
    @DisplayName("嵌入向量余弦相似度排序")
    class EmbeddingRanking {

        private final EmbeddingService service = new EmbeddingService();

        @Test
        @DisplayName("得分越高的排在越前面")
        void higherScoreFirst() {
            float[] query = {1f, 0f, 0f};
            // doc1: 完全相同 → 1.0
            // doc2: 无关联 → 0.0
            // doc3: 方向相同大小不同 → 1.0

            double sim1 = service.cosineSimilarity(query, new float[]{1f, 0f, 0f}); // 1.0
            double sim2 = service.cosineSimilarity(query, new float[]{0f, 0f, 1f}); // 0.0
            double sim3 = service.cosineSimilarity(query, new float[]{2f, 0f, 0f}); // 1.0

            assertThat(sim1).isGreaterThan(sim2);
            assertThat(sim3).isGreaterThan(sim2);
        }
    }
}
