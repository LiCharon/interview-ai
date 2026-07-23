package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.entity.KnowledgeChunk;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.entity.SearchEval;
import com.interviewai.mapper.KnowledgeChunkMapper;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.mapper.SearchEvalMapper;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.utils.Bm25Index;
import com.interviewai.utils.DeepSeekClient;
import com.interviewai.utils.RerankerClient;
import com.interviewai.utils.RagasMetrics;
import com.interviewai.vo.KnowledgeVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 混合检索服务实现 — BM25 + 向量 + Reranker 三阶段管道
 * <p>
 * Bm25Index 为 Spring 单例，启动时全量加载，写操作增量更新，不再每次搜索重建。
 */
@Slf4j
@Service
public class HybridSearchServiceImpl implements HybridSearchService {

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private KnowledgeChunkMapper knowledgeChunkMapper;

    @Resource
    private SearchEvalMapper searchEvalMapper;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private RerankerClient rerankerClient;

    @Resource
    private DeepSeekClient deepSeekClient;

    @Resource
    private Bm25Index bm25Index;

    // ==================== 混合检索 ====================

    @Override
    public List<KnowledgeVO> hybridSearch(String keyword, Long userId, int topK) {
        // Step 1: 加载该用户所有笔记
        List<KnowledgeEntry> allEntries = knowledgeEntryMapper.selectList(
                new LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));

        if (allEntries.isEmpty()) {
            return Collections.emptyList();
        }

        // Step 2: BM25 关键词召回 — 全局索引搜索后按用户过滤
        Set<Long> userEntryIds = allEntries.stream()
                .map(KnowledgeEntry::getId).collect(Collectors.toSet());
        List<Long> bm25Ids = bm25Index.search(keyword, topK * 2).stream()
                .filter(userEntryIds::contains)
                .collect(Collectors.toList());

        // Step 3: 向量语义召回 — chunk 级 + entry 级合并，不遗漏任何有 embedding 的笔记
        Set<Long> vectorIds = new LinkedHashSet<>();
        List<KnowledgeChunk> allChunks = knowledgeChunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeChunk>()
                        .in(KnowledgeChunk::getEntryId,
                                allEntries.stream().map(KnowledgeEntry::getId).collect(Collectors.toList()))
                        .isNotNull(KnowledgeChunk::getEmbedding)
                        .ne(KnowledgeChunk::getEmbedding, ""));

        float[] queryEmbedding = embeddingService.embed(keyword);
        Map<Long, Double> entryBestScore = new HashMap<>();

        // 路 1: 子块向量搜索（只搜 CHILD，小粒度匹配更精准）
        // entryBestParentId 记录每个 entry 最优子块所属的父块 ID，用于返回父块完整上下文
        Map<Long, Long> entryBestParentId = new HashMap<>();
        Map<Long, String> parentContentMap = new HashMap<>();
        for (KnowledgeChunk chunk : allChunks) {
            if ("PARENT".equals(chunk.getChunkType())) {
                parentContentMap.put(chunk.getId(), chunk.getContent());
                continue;
            }
            if (!"CHILD".equals(chunk.getChunkType())) continue;
            float[] chunkEmb = embeddingService.parseEmbedding(chunk.getEmbedding());
            if (chunkEmb == null) continue;
            double score = embeddingService.cosineSimilarity(queryEmbedding, chunkEmb);
            double current = entryBestScore.getOrDefault(chunk.getEntryId(), -1.0);
            if (score > current) {
                entryBestScore.put(chunk.getEntryId(), score);
                entryBestParentId.put(chunk.getEntryId(), chunk.getParentId());
            }
        }

        // 路 2: entry 级向量搜索（补充没有 chunk 但有 embedding 的笔记）
        List<KnowledgeEntry> embedCandidates = allEntries.stream()
                .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                .collect(Collectors.toList());
        for (KnowledgeEntry entry : embedCandidates) {
            if (entryBestScore.containsKey(entry.getId())) continue;
            float[] entryEmb = embeddingService.parseEmbedding(entry.getEmbedding());
            if (entryEmb == null) continue;
            double score = embeddingService.cosineSimilarity(queryEmbedding, entryEmb);
            entryBestScore.put(entry.getId(), score);
        }

        // 按分数降序，取 2×topK
        vectorIds = entryBestScore.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(topK * 2L)
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // Step 4: 合并去重
        Set<Long> mergedIds = new LinkedHashSet<>(bm25Ids);
        mergedIds.addAll(vectorIds);

        if (mergedIds.isEmpty()) {
            return Collections.emptyList();
        }

        // Step 5: Reranker 精排（向量召回的 entry 优先用父块完整段落，而非整篇全文）
        Map<Long, String> candidateDocs = new LinkedHashMap<>();
        for (Long id : mergedIds) {
            // 向量召回的 entry：用父块内容（完整段落上下文）
            Long parentId = entryBestParentId.get(id);
            if (parentId != null && parentContentMap.containsKey(parentId)) {
                candidateDocs.put(id, parentContentMap.get(parentId));
                continue;
            }
            // BM25 召回或无父块的 entry：用整篇内容
            for (KnowledgeEntry entry : allEntries) {
                if (entry.getId().equals(id)) {
                    candidateDocs.put(id, entry.getContent() != null ? entry.getContent() : "");
                    break;
                }
            }
        }

        List<RerankerClient.ScoredDoc> reranked = rerankerClient.rerank(keyword, candidateDocs, topK);

        // Step 6: 构建返回结果
        Map<Long, KnowledgeEntry> entryMap = allEntries.stream()
                .collect(Collectors.toMap(KnowledgeEntry::getId, e -> e, (a, b) -> a));

        List<KnowledgeVO> results = new ArrayList<>();
        for (RerankerClient.ScoredDoc doc : reranked) {
            KnowledgeEntry entry = entryMap.get(doc.entryId);
            if (entry != null) {
                KnowledgeVO vo = toVO(entry);
                vo.setSimilarityScore(doc.relevanceScore);
                results.add(vo);
            }
        }

        log.info("混合检索完成: keyword={}, bm25召回={}, 向量召回={}, 合并={}, 最终={}",
                keyword, bm25Ids.size(), vectorIds.size(), mergedIds.size(), results.size());
        return results;
    }

    // ==================== 三路检索对比 ====================

    @Override
    public Map<String, Object> searchCompare(String keyword, Long userId, int topK) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("query", keyword);
        report.put("topK", topK);

        List<KnowledgeEntry> allEntries = knowledgeEntryMapper.selectList(
                new LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));

        boolean empty = allEntries.isEmpty();
        report.put("totalNotes", allEntries.size());

        // 1. BM25（全局索引 + 按用户过滤）
        long bm25Start = System.currentTimeMillis();
        List<Long> bm25Ids = Collections.emptyList();
        if (!empty) {
            Set<Long> userEntryIds = allEntries.stream()
                    .map(KnowledgeEntry::getId).collect(Collectors.toSet());
            bm25Ids = bm25Index.search(keyword, topK).stream()
                    .filter(userEntryIds::contains)
                    .collect(Collectors.toList());
        }
        long bm25Time = System.currentTimeMillis() - bm25Start;
        report.put("bm25Results", toIdList(allEntries, bm25Ids));
        report.put("bm25Ms", bm25Time);

        // 2. 向量
        long vecStart = System.currentTimeMillis();
        List<KnowledgeVO> vecResults = Collections.emptyList();
        if (!empty) {
            List<KnowledgeEntry> embedCandidates = allEntries.stream()
                    .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                    .collect(Collectors.toList());
            vecResults = embeddingService.semanticSearch(keyword, embedCandidates, topK);
        }
        long vecTime = System.currentTimeMillis() - vecStart;
        report.put("vectorResults", vecResults);
        report.put("vectorMs", vecTime);

        // 3. 混合
        long hybStart = System.currentTimeMillis();
        List<KnowledgeVO> hybResults = hybridSearch(keyword, userId, topK);
        long hybTime = System.currentTimeMillis() - hybStart;
        report.put("hybridResults", hybResults);
        report.put("hybridMs", hybTime);

        log.info("三路检索对比完成: keyword={}, bm25={}ms, vector={}ms, hybrid={}ms",
                keyword, bm25Time, vecTime, hybTime);
        return report;
    }

    // ==================== 检索质量评估 ====================

    @Override
    public Map<String, Object> evalRecall(Long userId, String evalGroup, int topK) {
        // 加载评估数据集
        List<SearchEval> evalList = searchEvalMapper.selectList(
                new LambdaQueryWrapper<SearchEval>()
                        .eq(SearchEval::getEvalGroup, evalGroup));

        if (evalList.isEmpty()) {
            return Map.of("message", "评估数据集为空，请先添加标注数据",
                    "evalGroup", evalGroup);
        }

        // 预加载该用户所有笔记（用于过滤 BM25 结果 + 向量检索）
        List<KnowledgeEntry> allEntries = knowledgeEntryMapper.selectList(
                new LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));
        Set<Long> userEntryIds = allEntries.stream()
                .map(KnowledgeEntry::getId).collect(Collectors.toSet());
        List<KnowledgeEntry> embedCandidates = allEntries.stream()
                .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                .collect(Collectors.toList());

        // 三路各自的 recall@K 累加
        double bm25RecallSum = 0, vecRecallSum = 0, hybRecallSum = 0;
        double bm25MrrSum = 0, vecMrrSum = 0, hybMrrSum = 0;
        int count = evalList.size();

        for (SearchEval eval : evalList) {
            Set<Long> relevant = parseRelevantIds(eval.getRelevantIds());
            if (relevant.isEmpty()) {
                count--;
                continue;
            }

            // BM25
            List<Long> bm25Ids = bm25Index.search(eval.getQuery(), topK).stream()
                    .filter(userEntryIds::contains)
                    .collect(Collectors.toList());
            bm25RecallSum += recallAtK(relevant, bm25Ids);
            bm25MrrSum += mrr(relevant, bm25Ids);

            // 向量
            List<KnowledgeVO> vecResults = embeddingService.semanticSearch(
                    eval.getQuery(), embedCandidates, topK);
            List<Long> vecIds = vecResults.stream().map(KnowledgeVO::getId).collect(Collectors.toList());
            vecRecallSum += recallAtK(relevant, vecIds);
            vecMrrSum += mrr(relevant, vecIds);

            // 混合
            List<KnowledgeVO> hybResults = hybridSearch(eval.getQuery(), userId, topK);
            List<Long> hybIds = hybResults.stream().map(KnowledgeVO::getId).collect(Collectors.toList());
            hybRecallSum += recallAtK(relevant, hybIds);
            hybMrrSum += mrr(relevant, hybIds);
        }

        if (count == 0) {
            return Map.of("message", "评估数据集中无有效标注");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("evalGroup", evalGroup);
        result.put("topK", topK);
        result.put("evalCount", count);

        Map<String, Object> recall = new LinkedHashMap<>();
        recall.put("bm25", round2(bm25RecallSum / count));
        recall.put("vector", round2(vecRecallSum / count));
        recall.put("hybrid", round2(hybRecallSum / count));
        result.put("recall@K", recall);

        Map<String, Object> mrrMap = new LinkedHashMap<>();
        mrrMap.put("bm25", round2(bm25MrrSum / count));
        mrrMap.put("vector", round2(vecMrrSum / count));
        mrrMap.put("hybrid", round2(hybMrrSum / count));
        result.put("MRR", mrrMap);

        log.info("检索质量评估完成: group={}, count={}, recall@{} = bm25={} vec={} hyb={}",
                evalGroup, count, topK,
                recall.get("bm25"), recall.get("vector"), recall.get("hybrid"));

        return result;
    }

    // ==================== 混合检索 + AI 流式问答 ====================

    @Override
    public void hybridSearchAndAnswerStream(String keyword, Long userId, int topK,
                                            Consumer<String> onSources,
                                            Consumer<String> onChunk,
                                            Consumer<String> onDone) {
        // Step 1: 混合检索
        List<KnowledgeVO> results = hybridSearch(keyword, userId, topK);

        // Step 2: 推送来源
        String sourcesJson = JSONUtil.toJsonStr(
                results.stream().map(vo -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", vo.getId());
                    m.put("title", vo.getTitle());
                    m.put("score", Math.round(vo.getSimilarityScore() * 10000.0) / 10000.0);
                    return m;
                }).collect(Collectors.toList()));
        onSources.accept(sourcesJson);

        if (results.isEmpty()) {
            onDone.accept("暂无相关笔记，请先创建一些笔记。");
            return;
        }

        // Step 3: 构建上下文，流式生成回答
        StringBuilder context = new StringBuilder();
        for (int i = 0; i < results.size(); i++) {
            KnowledgeVO vo = results.get(i);
            context.append("【笔记").append(i + 1).append("】").append(vo.getTitle()).append("\n");
            String content = vo.getContent();
            if (content != null) {
                context.append(content, 0, Math.min(content.length(), 800)).append("\n\n");
            }
        }

        String systemPrompt = "你是一个知识库问答助手。基于用户提供的笔记内容回答问题，不要编造信息。如果笔记中没有相关内容，请如实告知。";
        String userPrompt = "用户问题：" + keyword + "\n\n相关笔记内容：\n" + context;

        // Step 4: 流式生成 (直接调 deepSeekClient，不经过 AiService)
        String fullAnswer = deepSeekClient.chatStream(systemPrompt, userPrompt, 0.5, onChunk);
        onDone.accept(fullAnswer);
    }

    // ==================== 私有方法 ====================

    /**
     * 根据 ID 列表构建简要结果（仅 id + title）
     */
    private List<Map<String, Object>> toIdList(List<KnowledgeEntry> allEntries, List<Long> ids) {
        Map<Long, KnowledgeEntry> map = allEntries.stream()
                .collect(Collectors.toMap(KnowledgeEntry::getId, e -> e, (a, b) -> a));
        return ids.stream()
                .filter(map::containsKey)
                .map(id -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", id);
                    m.put("title", map.get(id).getTitle());
                    return m;
                })
                .collect(Collectors.toList());
    }

    /**
     * 解析标注的相关笔记 ID
     */
    private Set<Long> parseRelevantIds(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptySet();
        }
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            Set<Long> ids = new HashSet<>();
            for (int i = 0; i < arr.size(); i++) {
                ids.add(arr.getLong(i));
            }
            return ids;
        } catch (Exception e) {
            log.warn("解析标注数据失败: {}", json);
            return Collections.emptySet();
        }
    }

    /**
     * Recall@K: 召回的 K 个结果中有多少是相关的 / 相关文档总数
     */
    private double recallAtK(Set<Long> relevant, List<Long> retrieved) {
        if (relevant.isEmpty()) return 0;
        long hit = retrieved.stream().filter(relevant::contains).count();
        return (double) hit / relevant.size();
    }

    /**
     * MRR (Mean Reciprocal Rank): 第一个相关文档的排名的倒数
     */
    private double mrr(Set<Long> relevant, List<Long> retrieved) {
        for (int i = 0; i < retrieved.size(); i++) {
            if (relevant.contains(retrieved.get(i))) {
                return 1.0 / (i + 1);
            }
        }
        return 0;
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private KnowledgeVO toVO(KnowledgeEntry entry) {
        KnowledgeVO vo = new KnowledgeVO();
        vo.setId(entry.getId());
        vo.setUserId(entry.getUserId());
        vo.setTitle(entry.getTitle());
        vo.setContent(entry.getContent());
        vo.setCategory(entry.getCategory());
        vo.setCategoryName(KnowledgeVO.categoryToName(entry.getCategory()));
        vo.setSubcategory(entry.getSubcategory());
        vo.setTags(entry.getTags());
        vo.setSourceUrl(entry.getSourceUrl());
        vo.setIsPublic(entry.getIsPublic());
        vo.setAiSummary(entry.getAiSummary());
        vo.setViewCount(entry.getViewCount());
        vo.setCreatedAt(entry.getCreatedAt());
        vo.setUpdatedAt(entry.getUpdatedAt());
        return vo;
    }

    // ==================== RAGAS 四维评估 ====================

    @Override
    public Map<String, Object> evalRagas(Long userId, String evalGroup, int topK,
                                          boolean generateAnswers) {
        // 加载评估数据集
        List<SearchEval> evalList = searchEvalMapper.selectList(
                new LambdaQueryWrapper<SearchEval>()
                        .eq(SearchEval::getEvalGroup, evalGroup));

        if (evalList.isEmpty()) {
            return Map.of("message", "评估数据集为空",
                    "evalGroup", evalGroup);
        }

        // 预加载用户笔记
        List<KnowledgeEntry> allEntries = knowledgeEntryMapper.selectList(
                new LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));
        Set<Long> userEntryIds = allEntries.stream()
                .map(KnowledgeEntry::getId).collect(Collectors.toSet());
        Map<Long, KnowledgeEntry> entryMap = allEntries.stream()
                .collect(Collectors.toMap(KnowledgeEntry::getId, e -> e, (a, b) -> a));
        List<KnowledgeEntry> embedCandidates = allEntries.stream()
                .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                .collect(Collectors.toList());
        List<KnowledgeChunk> allChunks = knowledgeChunkMapper.selectList(
                new LambdaQueryWrapper<KnowledgeChunk>()
                        .in(KnowledgeChunk::getEntryId, userEntryIds)
                        .isNotNull(KnowledgeChunk::getEmbedding)
                        .ne(KnowledgeChunk::getEmbedding, ""));

        // 预加载父块内容映射：entryId → 父块内容列表（用于返回完整段落上下文）
        Map<Long, List<String>> entryParentContents = new HashMap<>();
        for (KnowledgeChunk chunk : allChunks) {
            if ("PARENT".equals(chunk.getChunkType()) && chunk.getContent() != null) {
                entryParentContents.computeIfAbsent(chunk.getEntryId(), k -> new ArrayList<>())
                        .add(chunk.getContent());
            }
        }

        // 初始化 RAGAS 引擎
        RagasMetrics ragas = new RagasMetrics(deepSeekClient, embeddingService);

        // ========== 第一轮：生成所有 AI 回答（收集后批量预加载声明） ==========
        // 存储每轮的评估数据：query, bm25Ids/Contexts, vecIds/Contexts, hybIds/Contexts, relevant, ragAnswer
        List<Object[]> evalRounds = new ArrayList<>();
        List<String> allRagAnswers = new ArrayList<>();

        for (SearchEval eval : evalList) {
            Set<Long> relevant = parseRelevantIds(eval.getRelevantIds());
            if (relevant.isEmpty()) continue;

            // BM25 召回
            List<Long> bm25Ids = bm25Index.search(eval.getQuery(), topK).stream()
                    .filter(userEntryIds::contains).collect(Collectors.toList());
            List<String> bm25Contexts = idsToContents(bm25Ids, entryMap, entryParentContents);

            // 向量召回
            List<Long> vecIds = vectorSearch(eval.getQuery(), embedCandidates,
                    allChunks, topK);
            List<String> vecContexts = idsToContents(vecIds, entryMap, entryParentContents);

            // 混合召回
            Set<Long> hybMergeIds = new LinkedHashSet<>();
            int maxLen = Math.max(bm25Ids.size(), vecIds.size());
            for (int i = 0; i < maxLen && hybMergeIds.size() < topK; i++) {
                if (i < bm25Ids.size()) hybMergeIds.add(bm25Ids.get(i));
                if (i < vecIds.size()) hybMergeIds.add(vecIds.get(i));
            }
            List<Long> hybIds = new ArrayList<>(hybMergeIds);

            // AI 回答
            List<KnowledgeVO> hybResults = hybridSearch(eval.getQuery(), userId, topK);
            List<String> hybAnswerContexts = hybResults.stream()
                    .map(v -> v.getContent() != null ? v.getContent() : "")
                    .collect(Collectors.toList());
            String ragAnswer = null;
            if (generateAnswers) {
                ragAnswer = generateRagAnswer(eval.getQuery(), hybAnswerContexts, entryMap, hybIds);
            }

            evalRounds.add(new Object[]{eval.getQuery(), bm25Ids, bm25Contexts,
                    vecIds, vecContexts, hybIds, hybAnswerContexts, relevant, ragAnswer});
            if (ragAnswer != null) {
                allRagAnswers.add(ragAnswer);
            }
        }

        // 优化3: 批量预加载声明 — N 次 LLM 提取合并为 1 次
        if (!allRagAnswers.isEmpty()) {
            ragas.preloadClaims(allRagAnswers);
        }

        // ========== 第二轮：评估（声明从缓存读取） ==========
        MetricsAcc bm25Acc = new MetricsAcc();
        MetricsAcc vecAcc = new MetricsAcc();
        MetricsAcc hybAcc = new MetricsAcc();
        int count = 0;

        for (Object[] round : evalRounds) {
            String query = (String) round[0];
            List<Long> bm25Ids = castLongList(round[1]);
            List<String> bm25Contexts = castStringList(round[2]);
            List<Long> vecIds = castLongList(round[3]);
            List<String> vecContexts = castStringList(round[4]);
            List<Long> hybIds = castLongList(round[5]);
            List<String> hybAnswerContexts = castStringList(round[6]);
            Set<Long> relevant = (Set<Long>) round[7];
            String ragAnswer = (String) round[8];

            // BM25/Vector: 只评估检索维度（CP/CR）
            bm25Acc.add(ragas.evaluate(query, null, bm25Contexts,
                    bm25Ids, relevant, topK));
            vecAcc.add(ragas.evaluate(query, null, vecContexts,
                    vecIds, relevant, topK));
            // Hybrid: CP/CR + Faithfulness/AR
            hybAcc.add(ragas.evaluate(query, ragAnswer, hybAnswerContexts,
                    hybIds, relevant, topK));
            count++;
        }

        // 清理缓存
        ragas.clearCache();

        if (count == 0) {
            return Map.of("message", "评估数据集中无有效标注");
        }

        // 构建对比报告
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("evalGroup", evalGroup);
        report.put("topK", topK);
        report.put("queryCount", count);
        report.put("generateAnswers", generateAnswers);
        report.put("metrics", Map.of(
                "BM25", buildMetricsSummary(bm25Acc, count),
                "Vector", buildMetricsSummary(vecAcc, count),
                "Hybrid", buildMetricsSummary(hybAcc, count)
        ));

        log.info("RAGAS 评估完成: group={}, queries={}, topK={}",
                evalGroup, count, topK);
        return report;
    }

    // ==================== RAGAS 辅助方法 ====================

    @SuppressWarnings("unchecked")
    private List<Long> castLongList(Object obj) { return (List<Long>) obj; }
    @SuppressWarnings("unchecked")
    private List<String> castStringList(Object obj) { return (List<String>) obj; }

    /** ID 列表转文档内容列表（有父块时用父块完整段落，无父块则用 entry 全文） */
    private List<String> idsToContents(List<Long> ids, Map<Long, KnowledgeEntry> entryMap,
                                        Map<Long, List<String>> entryParentContents) {
        return ids.stream()
                .map(id -> {
                    List<String> parents = entryParentContents != null ? entryParentContents.get(id) : null;
                    if (parents != null && !parents.isEmpty()) {
                        // 有父块 → 返回所有父块内容（完整段落上下文）
                        return String.join("\n\n", parents);
                    }
                    KnowledgeEntry entry = entryMap.get(id);
                    return entry != null && entry.getContent() != null ? entry.getContent() : "";
                })
                .collect(Collectors.toList());
    }

    /** ID 列表转文档内容列表（保留旧签名，兼容无父块的调用） */
    private List<String> idsToContents(List<Long> ids, Map<Long, KnowledgeEntry> entryMap) {
        return idsToContents(ids, entryMap, null);
    }

    /** 向量召回（子块向量匹配 + entry 级兜底，不遗漏任何有 embedding 的笔记） */
    private List<Long> vectorSearch(String keyword, List<KnowledgeEntry> embedCandidates,
                                     List<KnowledgeChunk> allChunks, int topK) {
        float[] queryEmb = embeddingService.embed(keyword);
        Map<Long, Double> entryBestScore = new HashMap<>();

        // 路 1: 子块向量搜索（只搜 CHILD，小粒度匹配更精准）
        for (KnowledgeChunk chunk : allChunks) {
            if (!"CHILD".equals(chunk.getChunkType())) continue;
            float[] chunkEmb = embeddingService.parseEmbedding(chunk.getEmbedding());
            if (chunkEmb == null) continue;
            double score = embeddingService.cosineSimilarity(queryEmb, chunkEmb);
            double current = entryBestScore.getOrDefault(chunk.getEntryId(), -1.0);
            if (score > current) entryBestScore.put(chunk.getEntryId(), score);
        }

        // 路 2: entry 级向量搜索（补充没有 chunk 但有 embedding 的笔记）
        for (KnowledgeEntry entry : embedCandidates) {
            if (entryBestScore.containsKey(entry.getId())) continue; // chunk 路已有，跳过
            float[] entryEmb = embeddingService.parseEmbedding(entry.getEmbedding());
            if (entryEmb == null) continue;
            double score = embeddingService.cosineSimilarity(queryEmb, entryEmb);
            entryBestScore.put(entry.getId(), score);
        }

        return entryBestScore.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(topK)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /** 生成 RAG 回答（基于检索到的上下文） */
    private String generateRagAnswer(String keyword, List<String> contexts,
                                      Map<Long, KnowledgeEntry> entryMap,
                                      List<Long> retrievedIds) {
        if (contexts.isEmpty()) return null;
        try {
            StringBuilder ctx = new StringBuilder();
            for (int i = 0; i < Math.min(contexts.size(), 5); i++) {
                String content = contexts.get(i);
                ctx.append(content, 0, Math.min(content.length(), 500)).append("\n\n");
            }
            String system = "基于提供的文档内容回答问题，不要编造信息。";
            String prompt = "用户问题：" + keyword + "\n\n参考文档：\n" + ctx;
            return deepSeekClient.chat(system, prompt, 0.3);
        } catch (Exception e) {
            log.warn("RAG 回答生成失败: {}", e.getMessage());
            return null;
        }
    }

    /** 构建单路指标汇总 */
    private Map<String, Object> buildMetricsSummary(MetricsAcc acc, int count) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("contextPrecision", round4(acc.cpSum / count));
        summary.put("contextRecall", round4(acc.crSum / count));
        if (acc.hasGenMetrics) {
            summary.put("faithfulness", round4(acc.faithSum / count));
            summary.put("answerRelevancy", round4(acc.arSum / count));
        }
        return summary;
    }

    // ==================== 内部指标累加器 ====================

    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static class MetricsAcc {
        double cpSum, crSum, faithSum, arSum;
        boolean hasGenMetrics;

        @SuppressWarnings("unchecked")
        void add(Map<String, Object> evalResult) {
            cpSum += ((Number) evalResult.get("contextPrecision")).doubleValue();
            crSum += ((Number) evalResult.get("contextRecall")).doubleValue();
            if (evalResult.containsKey("faithfulness")) {
                faithSum += ((Number) evalResult.get("faithfulness")).doubleValue();
                arSum += ((Number) evalResult.get("answerRelevancy")).doubleValue();
                hasGenMetrics = true;
            }
        }
    }
}
