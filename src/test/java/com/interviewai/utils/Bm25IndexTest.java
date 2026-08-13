package com.interviewai.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

/**
 * Bm25Index 单元测试 — 验证 2-gram 分词和 BM25 排序
 */
@DisplayName("Bm25Index")
class Bm25IndexTest {

    /** 测试统一使用的归属用户 ID */
    private static final Long USER = 1L;

    // ==================== 2-gram 分词（间接验证：通过搜索结果体现） ====================

    @Nested
    @DisplayName("中文 2-gram 搜索")
    class ChineseBigram {

        @Test
        @DisplayName("搜索「线程安全」能命中包含该词的文档")
        void hitsMatchingBigram() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "Java 线程安全问题详解：synchronized 和 ReentrantLock");
            idx.addDocument(USER,2L, "Spring Boot 自动配置原理");

            List<Long> results = idx.search("线程安全", USER, 5);

            assertThat(results).contains(1L);   // 命中
            assertThat(results).doesNotContain(2L); // 不相关
        }

        @Test
        @DisplayName("「线程安全」关键词中「线程」+「程安」+「安全」三个 bigram 联合匹配")
        void bigramDecompositionCoversQuery() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "多线程编程中线程安全是核心问题");
            idx.addDocument(USER,2L, "食品安全标准");

            List<Long> results = idx.search("线程安全", USER, 5);

            // 文档1 同时命中「线程」「程安」「安全」得分更高
            assertThat(results.get(0)).isEqualTo(1L);
        }

        @Test
        @DisplayName("英文术语作为完整 token 搜索")
        void englishTermsAsWholeTokens() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "使用 ConcurrentHashMap 保证线程安全");
            idx.addDocument(USER,2L, "HashMap 在使用时需要额外同步");

            List<Long> results = idx.search("ConcurrentHashMap", USER, 5);

            assertThat(results).contains(1L);
            // 「concurrenthashmap」会被标准化为小写匹配
        }

        @Test
        @DisplayName("空查询返回空结果")
        void emptyQueryReturnsEmpty() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "一些内容");

            assertThat(idx.search("", USER, 5)).isEmpty();
            assertThat(idx.search(null, USER, 5)).isEmpty();
        }
    }

    // ==================== BM25 排序 ====================

    @Nested
    @DisplayName("BM25 排序质量")
    class Bm25Scoring {

        @Test
        @DisplayName("关键词出现在标题中的文档排名更高（标题+正文，TF更高）")
        void higherTermFrequencyGetsHigherScore() {
            Bm25Index idx = new Bm25Index();
            // 文档1：Redis 出现 4 次
            idx.addDocument(USER,1L, "Redis Redis Redis Redis 缓存策略详解");
            // 文档2：Redis 出现 1 次
            idx.addDocument(USER,2L, "Redis 是一个内存数据库");
            // 文档3：不相关
            idx.addDocument(USER,3L, "MySQL 索引优化实践");

            List<Long> results = idx.search("Redis", USER, 5);

            assertThat(results.get(0)).isEqualTo(1L);
            assertThat(results.get(1)).isEqualTo(2L);
            assertThat(results).doesNotContain(3L);
        }

        @Test
        @DisplayName("TopK 截断：只返回请求数量的结果")
        void respectsTopK() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "Redis 缓存");
            idx.addDocument(USER,2L, "Redis 集群");
            idx.addDocument(USER,3L, "Redis 持久化");
            idx.addDocument(USER,4L, "Redis 哨兵");

            List<Long> results = idx.search("Redis", USER, 2);

            assertThat(results).hasSize(2);
        }
    }

    // ==================== 文档管理 ====================

    @Nested
    @DisplayName("文档生命周期")
    class DocumentLifecycle {

        @Test
        @DisplayName("移除文档后不再出现在搜索结果中")
        void removedDocumentExcludedFromSearch() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "Redis 缓存");
            idx.addDocument(USER,2L, "Redis 集群");

            idx.removeDocument(1L);

            List<Long> results = idx.search("Redis", USER, 5);
            assertThat(results).containsOnly(2L);
        }

        @Test
        @DisplayName("更新文档内容后使用新内容索引")
        void updateDocumentReIndexesWithNewContent() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "旧内容 关于 Python");
            idx.addDocument(USER,1L, "新内容 关于 Java 线程安全");

            // 旧关键词不应命中
            List<Long> pythonResults = idx.search("Python", USER, 5);
            assertThat(pythonResults).isEmpty();

            // 新关键词应命中
            List<Long> javaResults = idx.search("Java", USER, 5);
            assertThat(javaResults).contains(1L);
        }

        @Test
        @DisplayName("空内容文档不参与索引")
        void emptyContentNotIndexed() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, null);
            idx.addDocument(USER,2L, "");
            idx.addDocument(USER,3L, "   ");
            idx.addDocument(USER,4L, "正常内容");

            assertThat(idx.size()).isEqualTo(1);
        }

        @Test
        @DisplayName("用户隔离：不同用户的文档互不可见，个人知识库互不串扰")
        void userIsolation() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(1L, 11L, "Redis 缓存策略");
            idx.addDocument(2L, 21L, "Redis 集群方案");

            // 用户1 只能搜到自己（11），用户2 只能搜到自己（21）
            assertThat(idx.search("Redis", 1L, 5)).containsOnly(11L);
            assertThat(idx.search("Redis", 2L, 5)).containsOnly(21L);
            // 无文档的用户搜不到任何内容
            assertThat(idx.search("Redis", 3L, 5)).isEmpty();
        }

        @Test
        @DisplayName("批量添加文档")
        void batchAddDocuments() {
            Bm25Index idx = new Bm25Index();
            idx.addDocuments(USER, Map.of(
                    1L, "Redis 缓存穿透解决方案",
                    2L, "MySQL 慢查询优化",
                    3L, "JVM 垃圾回收机制"
            ));

            assertThat(idx.size()).isEqualTo(3);
            assertThat(idx.search("缓存", USER, 1)).contains(1L);
            assertThat(idx.search("JVM", USER, 1)).contains(3L);
        }
    }

    // ==================== 边界情况 ====================

    @Nested
    @DisplayName("边界情况")
    class EdgeCases {

        @Test
        @DisplayName("空索引搜索返回空")
        void searchEmptyIndexReturnsEmpty() {
            Bm25Index idx = new Bm25Index();
            assertThat(idx.search("anything", USER, 5)).isEmpty();
            assertThat(idx.size()).isEqualTo(0);
        }

        @Test
        @DisplayName("中英文混合文本正确分词")
        void mixedChineseEnglishTokenization() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "Java 中 HashMap 的 put 方法实现");

            // 英文关键词
            assertThat(idx.search("HashMap", USER, 1)).contains(1L);
            // 中文关键词
            assertThat(idx.search("方法实现", USER, 1)).contains(1L);
        }

        @Test
        @DisplayName("TopK=0 也返回空")
        void zeroTopKReturnsEmpty() {
            Bm25Index idx = new Bm25Index();
            idx.addDocument(USER,1L, "Redis 缓存");

            // 传 0 也是 0 条
            assertThat(idx.search("Redis", USER, 0)).isEmpty();
        }
    }
}
