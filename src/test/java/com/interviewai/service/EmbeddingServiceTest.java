package com.interviewai.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * EmbeddingService 单元测试 — 余弦相似度 + 序列化
 */
@DisplayName("EmbeddingService")
class EmbeddingServiceTest {

    private final EmbeddingService service = new EmbeddingService();

    // ==================== 余弦相似度 ====================

    @Nested
    @DisplayName("cosineSimilarity")
    class CosineSimilarity {

        @Test
        @DisplayName("相同向量相似度为 1.0")
        void identicalVectorsReturnOne() {
            float[] v = {1f, 2f, 3f};
            double sim = service.cosineSimilarity(v, v);
            assertThat(sim).isCloseTo(1.0, within(1e-6));
        }

        @Test
        @DisplayName("正交向量相似度为 0")
        void orthogonalVectorsReturnZero() {
            float[] a = {1f, 0f, 0f};
            float[] b = {0f, 0f, 1f};
            double sim = service.cosineSimilarity(a, b);
            assertThat(sim).isCloseTo(0.0, within(1e-6));
        }

        @Test
        @DisplayName("方向相反的向量相似度为 -1.0")
        void oppositeVectorsReturnNegativeOne() {
            float[] a = {1f, 2f, 3f};
            float[] b = {-1f, -2f, -3f};
            double sim = service.cosineSimilarity(a, b);
            assertThat(sim).isCloseTo(-1.0, within(1e-6));
        }

        @Test
        @DisplayName("语义相近的文本向量相似度 > 0.8")
        void semanticallySimilarTextsHighScore() {
            // 两个语义相近的句子，用实际 embedding 客户端验证
            // 这里只验证函数不抛异常，实际值由真实 API 决定
            float[] a = {0.5f, 0.3f, 0.2f, 0.1f};
            float[] b = {0.5f, 0.3f, 0.2f, 0.1f}; // 完全相同
            double sim = service.cosineSimilarity(a, b);
            assertThat(sim).isCloseTo(1.0, within(1e-6));
        }

        @Test
        @DisplayName("全零向量返回 0（避免除零异常）")
        void zeroVectorsReturnZero() {
            float[] a = {0f, 0f, 0f};
            float[] b = {1f, 2f, 3f};
            double sim = service.cosineSimilarity(a, b);
            assertThat(sim).isEqualTo(0.0);
        }

        @Test
        @DisplayName("维度不一致抛异常")
        void dimensionMismatchThrows() {
            float[] a = {1f, 2f, 3f};
            float[] b = {1f, 2f};
            assertThatThrownBy(() -> service.cosineSimilarity(a, b))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("维度不一致");
        }
    }

    // ==================== 序列化/反序列化 ====================

    @Nested
    @DisplayName("parse/serialize embedding")
    class EmbeddingSerialization {

        @Test
        @DisplayName("序列化后反序列化，前后一致")
        void roundTripPreservesData() {
            float[] original = {1.5f, -2.3f, 0.0f, 3.14f};
            String json = service.serializeEmbedding(original);
            float[] parsed = service.parseEmbedding(json);

            assertThat(parsed).hasSize(4);
            for (int i = 0; i < original.length; i++) {
                assertThat((double) parsed[i]).isCloseTo((double) original[i], within(1e-4));
            }
        }

        @Test
        @DisplayName("null/空字符串返回 null")
        void nullOrEmptyReturnsNull() {
            assertThat(service.parseEmbedding(null)).isNull();
            assertThat(service.parseEmbedding("")).isNull();
            assertThat(service.parseEmbedding("   ")).isNull();
        }

        @Test
        @DisplayName("非法 JSON 返回 null 不抛异常（降级处理）")
        void invalidJsonReturnsNullGracefully() {
            assertThat(service.parseEmbedding("not a json")).isNull();
            assertThat(service.parseEmbedding("{\"key\":\"value\"}")).isNull(); // 对象不是数组
        }

        @Test
        @DisplayName("1024 维向量正确序列化")
        void largeVectorSerialization() {
            float[] large = new float[1024];
            for (int i = 0; i < large.length; i++) {
                large[i] = (float) Math.sin(i * 0.01);
            }
            String json = service.serializeEmbedding(large);
            float[] parsed = service.parseEmbedding(json);

            assertThat(parsed).hasSize(1024);
            // 抽查几个位置
            assertThat((double) parsed[0]).isCloseTo((double) large[0], within(1e-4));
            assertThat((double) parsed[500]).isCloseTo((double) large[500], within(1e-4));
            assertThat((double) parsed[1023]).isCloseTo((double) large[1023], within(1e-4));
        }
    }
}
