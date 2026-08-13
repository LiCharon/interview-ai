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

    /** 文档存储: entryId → content */
    private final Map<Long, String> documents = new HashMap<>();

    /** 文档词数缓存: entryId → token 数（避免每次搜索重新分词算长度） */
    private final Map<Long, Integer> docLengths = new HashMap<>();

    /** 倒排索引: term → (entryId → termFrequency) */
    private final Map<String, Map<Long, Integer>> invertedIndex = new ConcurrentHashMap<>();

    /** 文档频率: term → 包含该term的文档数 */
    private final Map<String, Integer> docFrequency = new ConcurrentHashMap<>();

    /** 已索引文档总数 */
    private int totalDocs = 0;

    /** 所有文档平均长度 (词数) */
    private double avgDocLength = 0;

    private final Object indexLock = new Object();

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
                    indexDocumentLocked(entry.getId(), ContentCleaner.forEmbedding(raw));
                }
            }
            log.info("BM25 索引初始化完成: {} 条笔记", totalDocs);
        } catch (Exception e) {
            log.error("BM25 索引初始化失败，搜索将降级为纯向量检索", e);
        }
    }

    /**
     * 添加一篇文档到索引（单条，供测试和外部调用）
     */
    public void addDocument(Long entryId, String content) {
        addOrUpdateDocument(entryId, content);
    }

    /**
     * 添加或更新一篇文档到索引（增量接口，供 KnowledgeService 调用）
     *
     * @param entryId 笔记 ID
     * @param content 标题 + 正文（拼接后传入）
     */
    public void addOrUpdateDocument(Long entryId, String content) {
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        synchronized (indexLock) {
            // 如果已存在，先移除旧的倒排项
            String oldContent = documents.get(entryId);
            if (oldContent != null) {
                removeDocumentLocked(entryId, oldContent);
            }
            indexDocumentLocked(entryId, content);
        }
    }

    /**
     * 批量添加文档（仅 init 场景使用，已在锁内调用 indexDocumentLocked）
     */
    public void addDocuments(Map<Long, String> docs) {
        synchronized (indexLock) {
            for (Map.Entry<Long, String> entry : docs.entrySet()) {
                indexDocumentLocked(entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * 移除文档
     */
    public void removeDocument(Long entryId) {
        synchronized (indexLock) {
            String content = documents.get(entryId);
            if (content == null) return;
            removeDocumentLocked(entryId, content);
        }
    }

    /**
     * BM25 搜索，返回 entryId 列表（按 BM25 分数降序）
     *
     * @param query 搜索查询
     * @param topK  返回条数
     * @return entryId 列表（有序）
     */
    public List<Long> search(String query, int topK) {
        if (query == null || query.trim().isEmpty() || totalDocs == 0) {
            return Collections.emptyList();
        }

        List<String> queryTokens = tokenize(query);
        if (queryTokens.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> uniqueTokens = new HashSet<>(queryTokens);
        Map<Long, Double> scores = new HashMap<>();

        for (String token : uniqueTokens) {
            Map<Long, Integer> postings = invertedIndex.get(token);
            if (postings == null) {
                continue;
            }

            int df = postings.size();
            double idf = Math.log(1.0 + (totalDocs - df + 0.5) / (df + 0.5));

            for (Map.Entry<Long, Integer> posting : postings.entrySet()) {
                Long docId = posting.getKey();
                int tf = posting.getValue();
                Integer docLen = docLengths.get(docId);
                if (docLen == null || docLen == 0 || avgDocLength == 0) continue;

                double normedTf = tf * (K1 + 1) / (tf + K1 * (1 - B + B * docLen / avgDocLength));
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
        return totalDocs;
    }

    // ==================== 内部索引操作（必须在 indexLock 内调用） ====================

    /** 在锁内执行：将一篇文档加入倒排索引 */
    private void indexDocumentLocked(Long entryId, String content) {
        List<String> tokens = tokenize(content);
        int oldCount = totalDocs;
        documents.put(entryId, content);
        docLengths.put(entryId, tokens.size());
        totalDocs = documents.size();

        Map<String, Integer> termFreqs = new HashMap<>();
        for (String token : tokens) {
            termFreqs.merge(token, 1, Integer::sum);
        }

        for (Map.Entry<String, Integer> tf : termFreqs.entrySet()) {
            String term = tf.getKey();
            invertedIndex.computeIfAbsent(term, k -> new ConcurrentHashMap<>())
                    .put(entryId, tf.getValue());
            docFrequency.merge(term, 1, Integer::sum);
        }

        // 增量维护平均文档长度：新平均 = (旧平均×旧数 + 新文档词数) / 新数
        avgDocLength = (avgDocLength * oldCount + tokens.size()) / totalDocs;
    }

    /** 在锁内执行：从倒排索引中移除一篇文档 */
    private void removeDocumentLocked(Long entryId, String content) {
        List<String> tokens = tokenize(content);
        Map<String, Integer> termFreqs = new HashMap<>();
        for (String token : tokens) {
            termFreqs.merge(token, 1, Integer::sum);
        }

        for (String term : termFreqs.keySet()) {
            Map<Long, Integer> postings = invertedIndex.get(term);
            if (postings != null) {
                postings.remove(entryId);
                if (postings.isEmpty()) {
                    invertedIndex.remove(term);
                    docFrequency.remove(term);
                }
            }

            Integer df = docFrequency.get(term);
            if (df != null) {
                if (df <= 1) {
                    docFrequency.remove(term);
                } else {
                    docFrequency.put(term, df - 1);
                }
            }
        }

        documents.remove(entryId);
        int oldCount = totalDocs;
        docLengths.remove(entryId);
        totalDocs = documents.size();

        // 增量维护平均文档长度：新平均 = (旧平均×旧数 - 删掉文档词数) / 新数
        avgDocLength = totalDocs > 0
                ? (avgDocLength * oldCount - tokens.size()) / totalDocs
                : 0;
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
