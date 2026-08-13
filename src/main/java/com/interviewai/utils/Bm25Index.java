package com.interviewai.utils;

import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeEntryMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * BM25 关键词索引 — 轻量级全文检索，Spring 单例
 * <p>
 * 基于 2-gram 分词 + BM25 公式：
 * score(D,Q) = Σ IDF(qi) × TF(qi,D) × (k1+1) / (TF(qi,D) + k1×(1-b+b×|D|/avgDL))
 * <p>
 * 启动时从 DB 加载全量笔记建索引，后续通过 {@link #addOrUpdateDocument} / {@link #removeDocument}
 * 增量维护，避免每次搜索重建。
 * <p>
 * 线程安全：所有写操作同步在 indexLock 上。
 */
@Slf4j
@Component
public class Bm25Index {

    // BM25 参数
    private static final double K1 = 1.5;
    private static final double B = 0.75;

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    /** 文档存储: entryId → 文档信息（归属用户 + 内容 + 词数缓存） */
    private final Map<Long, DocumentInfo> documents = new HashMap<>();

    /** 倒排索引: term → userId → (entryId → termFrequency)，按用户隔离，个人知识库互不可见 */
    private final Map<String, Map<Long, Map<Long, Integer>>> invertedIndex = new ConcurrentHashMap<>();

    /** 每用户已索引文档数 */
    private final Map<Long, Integer> userDocCounts = new HashMap<>();

    /** 每用户文档平均长度 (词数)，BM25 长度归一化按用户口径 */
    private final Map<Long, Double> avgDocLengthByUser = new HashMap<>();

    private final Object indexLock = new Object();

    /** 索引内的一篇文档 */
    private static class DocumentInfo {
        final Long userId;
        final String content;
        final int tokenCount;

        DocumentInfo(Long userId, String content, int tokenCount) {
            this.userId = userId;
            this.content = content;
            this.tokenCount = tokenCount;
        }
    }

    /**
     * 启动时从数据库加载全量笔记，构建初始索引
     */
    @PostConstruct
    public void init() {
        try {
            List<KnowledgeEntry> entries = knowledgeEntryMapper.selectList(null);
            if (entries.isEmpty()) {
                log.info("BM25 索引初始化完成: 0 条笔记");
                return;
            }
            synchronized (indexLock) {
                for (KnowledgeEntry entry : entries) {
                    String raw = entry.getTitle() + " " +
                            (entry.getContent() != null ? entry.getContent() : "");
                    indexDocumentLocked(entry.getUserId(), entry.getId(),
                            ContentCleaner.forEmbedding(raw));
                }
            }
            log.info("BM25 索引初始化完成: {} 条笔记", documents.size());
        } catch (Exception e) {
            log.error("BM25 索引初始化失败，搜索将降级为纯向量检索", e);
        }
    }

    /**
     * 添加一篇文档到索引（单条，供测试和外部调用）
     */
    public void addDocument(Long userId, Long entryId, String content) {
        addOrUpdateDocument(userId, entryId, content);
    }

    /**
     * 添加或更新一篇文档到索引（增量接口，供 KnowledgeService 调用）
     *
     * @param userId  笔记归属用户（个人知识库按用户隔离）
     * @param entryId 笔记 ID
     * @param content 标题 + 正文（拼接后传入）
     */
    public void addOrUpdateDocument(Long userId, Long entryId, String content) {
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        synchronized (indexLock) {
            // 如果已存在，先移除旧的倒排项（用索引内记录的归属用户）
            DocumentInfo old = documents.get(entryId);
            if (old != null) {
                removeDocumentLocked(entryId, old);
            }
            indexDocumentLocked(userId, entryId, content);
        }
    }

    /**
     * 批量添加文档（供测试和全量重建场景使用）
     *
     * @param userId 文档归属用户
     * @param docs   entryId → 内容
     */
    public void addDocuments(Long userId, Map<Long, String> docs) {
        synchronized (indexLock) {
            for (Map.Entry<Long, String> entry : docs.entrySet()) {
                indexDocumentLocked(userId, entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * 移除文档
     */
    public void removeDocument(Long entryId) {
        synchronized (indexLock) {
            DocumentInfo doc = documents.get(entryId);
            if (doc == null) return;
            removeDocumentLocked(entryId, doc);
        }
    }

    /**
     * BM25 搜索，返回 entryId 列表（按 BM25 分数降序）
     * <p>
     * 只在该用户的文档范围内计算 idf 和长度归一化，个人知识库互不可见。
     *
     * @param query  搜索查询
     * @param userId 搜索用户的 ID（数据隔离边界）
     * @param topK   返回条数
     * @return entryId 列表（有序）
     */
    public List<Long> search(String query, Long userId, int topK) {
        if (query == null || query.trim().isEmpty()) {
            return Collections.emptyList();
        }
        int userTotal = userDocCounts.getOrDefault(userId, 0);
        if (userTotal == 0) {
            return Collections.emptyList();
        }

        List<String> queryTokens = tokenize(query);
        if (queryTokens.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> uniqueTokens = new HashSet<>(queryTokens);
        double avgDL = avgDocLengthByUser.getOrDefault(userId, 0.0);
        Map<Long, Double> scores = new HashMap<>();

        for (String token : uniqueTokens) {
            Map<Long, Map<Long, Integer>> userPostings = invertedIndex.get(token);
            if (userPostings == null) continue;
            Map<Long, Integer> postings = userPostings.get(userId);
            if (postings == null || postings.isEmpty()) continue;

            int df = postings.size();
            double idf = Math.log(1.0 + (userTotal - df + 0.5) / (df + 0.5));

            for (Map.Entry<Long, Integer> posting : postings.entrySet()) {
                Long docId = posting.getKey();
                int tf = posting.getValue();
                DocumentInfo doc = documents.get(docId);
                if (doc == null || doc.tokenCount == 0 || avgDL == 0) continue;

                double normedTf = tf * (K1 + 1) / (tf + K1 * (1 - B + B * doc.tokenCount / avgDL));
                double score = idf * normedTf;

                scores.merge(docId, score, Double::sum);
            }
        }

        return scores.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(topK)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 获取索引中文档数量
     */
    public int size() {
        return documents.size();
    }

    // ==================== 内部索引操作（必须在 indexLock 内调用） ====================

    /** 在锁内执行：将一篇文档加入倒排索引 */
    private void indexDocumentLocked(Long userId, Long entryId, String content) {
        List<String> tokens = tokenize(content);
        int oldCount = userDocCounts.getOrDefault(userId, 0);
        documents.put(entryId, new DocumentInfo(userId, content, tokens.size()));
        userDocCounts.put(userId, oldCount + 1);

        Map<String, Integer> termFreqs = new HashMap<>();
        for (String token : tokens) {
            termFreqs.merge(token, 1, Integer::sum);
        }

        for (Map.Entry<String, Integer> tf : termFreqs.entrySet()) {
            String term = tf.getKey();
            invertedIndex.computeIfAbsent(term, k -> new ConcurrentHashMap<>())
                    .computeIfAbsent(userId, k -> new ConcurrentHashMap<>())
                    .put(entryId, tf.getValue());
        }

        // 增量维护该用户的平均文档长度：新平均 = (旧平均×旧数 + 新文档词数) / 新数
        double oldAvg = avgDocLengthByUser.getOrDefault(userId, 0.0);
        avgDocLengthByUser.put(userId, (oldAvg * oldCount + tokens.size()) / (oldCount + 1));
    }

    /** 在锁内执行：从倒排索引中移除一篇文档 */
    private void removeDocumentLocked(Long entryId, DocumentInfo doc) {
        String content = doc.content;
        List<String> tokens = tokenize(content);
        Map<String, Integer> termFreqs = new HashMap<>();
        for (String token : tokens) {
            termFreqs.merge(token, 1, Integer::sum);
        }

        for (String term : termFreqs.keySet()) {
            Map<Long, Map<Long, Integer>> userPostings = invertedIndex.get(term);
            if (userPostings == null) continue;
            Map<Long, Integer> postings = userPostings.get(doc.userId);
            if (postings != null) {
                postings.remove(entryId);
                if (postings.isEmpty()) {
                    userPostings.remove(doc.userId);
                    if (userPostings.isEmpty()) {
                        invertedIndex.remove(term);
                    }
                }
            }
        }

        documents.remove(entryId);
        int oldCount = userDocCounts.getOrDefault(doc.userId, 0);
        int newCount = oldCount - 1;
        if (newCount <= 0) {
            userDocCounts.remove(doc.userId);
            avgDocLengthByUser.remove(doc.userId);
        } else {
            userDocCounts.put(doc.userId, newCount);
            // 增量维护该用户的平均文档长度：新平均 = (旧平均×旧数 - 删掉文档词数) / 新数
            double oldAvg = avgDocLengthByUser.getOrDefault(doc.userId, 0.0);
            avgDocLengthByUser.put(doc.userId,
                    (oldAvg * oldCount - tokens.size()) / newCount);
        }
    }

    // ==================== 2-gram 分词 ====================

    /**
     * 针对中文混合英文的 2-gram 分词
     * <p>
     * 中文字符相邻组成 bigram："线程安全" = ["线程","程安","安全"]
     * 连续英文字母/数字按空格切分，作为整体 term
     */
    private List<String> tokenize(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyList();
        }

        List<String> tokens = new ArrayList<>();
        StringBuilder alphaBuffer = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (isCJK(c)) {
                if (alphaBuffer.length() > 0) {
                    tokens.add(alphaBuffer.toString().toLowerCase());
                    alphaBuffer.setLength(0);
                }
                if (i + 1 < text.length() && isCJK(text.charAt(i + 1))) {
                    tokens.add(String.valueOf(c) + text.charAt(i + 1));
                } else {
                    tokens.add(String.valueOf(c));
                }
            } else if (Character.isLetterOrDigit(c)) {
                alphaBuffer.append(c);
            } else {
                if (alphaBuffer.length() > 0) {
                    tokens.add(alphaBuffer.toString().toLowerCase());
                    alphaBuffer.setLength(0);
                }
            }
        }

        if (alphaBuffer.length() > 0) {
            tokens.add(alphaBuffer.toString().toLowerCase());
        }

        return tokens;
    }

    private boolean isCJK(char c) {
        return (c >= 0x4E00 && c <= 0x9FFF)
                || (c >= 0x3400 && c <= 0x4DBF)
                || (c >= 0xF900 && c <= 0xFAFF);
    }
}
