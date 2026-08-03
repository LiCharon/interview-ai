package com.interviewai.utils;

import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.entity.KnowledgeChunk;
import com.interviewai.entity.SearchEval;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.mapper.KnowledgeChunkMapper;
import com.interviewai.mapper.SearchEvalMapper;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.vo.KnowledgeVO;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 混合检索管道诊断 — 拆开 BM25/Chunk向量/Reranker 每一步，看问题出在哪
 * <p>
 * 触发：默认 @Disabled；手动开 = 删注解 → {@code mvn test -Dtest=HybridPipelineDiagnosticTest}（需 dev 库 + 硅基流动 API），跑完恢复
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("dev")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("混合检索管道诊断")
@Disabled("离线诊断：需 dev 库 + 硅基流动 API。开启 = 删注解 → mvn test -Dtest=HybridPipelineDiagnosticTest，跑完恢复")
class HybridPipelineDiagnosticTest {

    @Resource private KnowledgeEntryMapper entryMapper;
    @Resource private KnowledgeChunkMapper chunkMapper;
    @Resource private SearchEvalMapper evalMapper;
    @Resource private EmbeddingService embedService;
    @Resource private HybridSearchService hybridService;
    @Resource private Bm25Index bm25Index;

    private Long userId;

    @BeforeAll
    void findUser() {
        List<KnowledgeEntry> entries = entryMapper.selectList(null);
        userId = entries.isEmpty() ? 1L : entries.get(0).getUserId();
    }

    @Test
    @DisplayName("诊断 baseline 中 Hybrid 输给 Entry 的典型 case")
    void diagnose() {
        List<KnowledgeEntry> allEntries = entryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));
        Map<Long, KnowledgeEntry> entryMap = allEntries.stream()
                .collect(Collectors.toMap(KnowledgeEntry::getId, e -> e, (a, b) -> a));
        Set<Long> userEntryIds = allEntries.stream().map(KnowledgeEntry::getId).collect(Collectors.toSet());

        List<KnowledgeChunk> allChunks = chunkMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeChunk>()
                        .in(KnowledgeChunk::getEntryId, userEntryIds)
                        .isNotNull(KnowledgeChunk::getEmbedding)
                        .ne(KnowledgeChunk::getEmbedding, ""));

        // 手选几个典型 query：Entry 赢 vs Hybrid 赢 vs 两路都挂
        String[] queries = {
                "Redis 集群模式怎么分片",       // baseline: Entry CR=1.0, Hybrid CR=0.0
                "synchronized 在 JVM 底层是怎么实现的", // baseline: Entry CP=0.94, Hybrid CP=0.06
                "Python 的 @ 语法是什么原理",   // baseline: Entry CR=0, Hybrid CR=1.0
                "数据库事务原理",               // mixed: Entry CP=0.20, Hybrid CP=0.49
        };

        int K = 5;

        for (String query : queries) {
            System.out.println("\n" + "=".repeat(80));
            System.out.println("  QUERY: " + query);
            System.out.println("=".repeat(80));

            // ===== Step 1: BM25 召回 =====
            List<Long> bm25Ids = bm25Index.search(query, K * 2).stream()
                    .filter(userEntryIds::contains).collect(Collectors.toList());
            System.out.println("\n  [Step 1] BM25 recall (topK*2=" + (K*2) + "):");
            for (int i = 0; i < bm25Ids.size(); i++) {
                KnowledgeEntry e = entryMap.get(bm25Ids.get(i));
                System.out.printf("    #%d  id=%d  title=%s%n", i+1, bm25Ids.get(i),
                        e != null ? e.getTitle() : "???");
            }

            // ===== Step 2: Chunk 向量召回 =====
            float[] qEmb = embedService.embed(query);
            Map<Long, Double> chunkScores = new LinkedHashMap<>();
            Map<Long, Long> bestParent = new HashMap<>();
            Map<Long, String> parentContent = new HashMap<>();

            for (KnowledgeChunk c : allChunks) {
                if ("PARENT".equals(c.getChunkType())) {
                    parentContent.put(c.getId(), c.getContent());
                    continue;
                }
                if (!"CHILD".equals(c.getChunkType())) continue;
                float[] cEmb = embedService.parseEmbedding(c.getEmbedding());
                if (cEmb == null) continue;
                double sim = embedService.cosineSimilarity(qEmb, cEmb);
                double cur = chunkScores.getOrDefault(c.getEntryId(), -1.0);
                if (sim > cur) {
                    chunkScores.put(c.getEntryId(), sim);
                    bestParent.put(c.getEntryId(), c.getParentId());
                }
            }
            // entry 级兜底
            for (KnowledgeEntry e : allEntries) {
                if (chunkScores.containsKey(e.getId())) continue;
                if (e.getEmbedding() == null || e.getEmbedding().isEmpty()) continue;
                float[] eEmb = embedService.parseEmbedding(e.getEmbedding());
                if (eEmb == null) continue;
                chunkScores.put(e.getId(), embedService.cosineSimilarity(qEmb, eEmb));
            }

            List<Long> vecIds = chunkScores.entrySet().stream()
                    .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                    .limit(K * 2L).map(Map.Entry::getKey)
                    .collect(Collectors.toList());

            System.out.println("\n  [Step 2] Chunk Vector recall (topK*2=" + (K*2) + "):");
            for (int i = 0; i < vecIds.size(); i++) {
                KnowledgeEntry e = entryMap.get(vecIds.get(i));
                double score = chunkScores.get(vecIds.get(i));
                System.out.printf("    #%d  id=%d  cos=%.4f  title=%s%n", i+1, vecIds.get(i),
                        score, e != null ? e.getTitle() : "???");
            }

            // ===== Step 3: 合并去重 =====
            Set<Long> merged = new LinkedHashSet<>(bm25Ids);
            merged.addAll(vecIds);
            System.out.println("\n  [Step 3] Merged (BM25 first, then Vector):");
            int idx = 1;
            for (Long id : merged) {
                KnowledgeEntry e = entryMap.get(id);
                boolean fromBM25 = bm25Ids.contains(id);
                boolean fromVec = vecIds.contains(id);
                System.out.printf("    #%d  id=%d  sources=%s%s  title=%s%n", idx++, id,
                        fromBM25 ? "BM25" : "", fromVec ? "Vector" : "",
                        e != null ? e.getTitle() : "???");
            }

            // ===== Step 4: Reranker 精排 =====
            // 直接调 hybridService 拿到精排结果
            List<KnowledgeVO> hybridResults = hybridService.hybridSearch(query, userId, K);
            System.out.println("\n  [Step 4] After Reranker (final TopK=" + K + "):");
            for (int i = 0; i < hybridResults.size(); i++) {
                KnowledgeVO v = hybridResults.get(i);
                System.out.printf("    #%d  id=%d  score=%.4f  title=%s%n",
                        i+1, v.getId(), v.getSimilarityScore(), v.getTitle());
            }

            // ===== Step 5: 对比纯 Entry 向量 =====
            // 使用 full entry vector search (跟测试里一样的逻辑)
            List<KnowledgeEntry> embedEntries = allEntries.stream()
                    .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                    .collect(Collectors.toList());
            List<Map.Entry<Long, Double>> entryScored = new ArrayList<>();
            for (KnowledgeEntry e : embedEntries) {
                float[] eEmb = embedService.parseEmbedding(e.getEmbedding());
                if (eEmb == null) continue;
                double sim = embedService.cosineSimilarity(qEmb, eEmb);
                entryScored.add(new AbstractMap.SimpleEntry<>(e.getId(), sim));
            }
            entryScored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
            List<Long> entryTopK = entryScored.stream().limit(K).map(Map.Entry::getKey)
                    .collect(Collectors.toList());

            System.out.println("\n  [Step 5] Pure Entry Vector (final TopK=" + K + "):");
            for (int i = 0; i < entryTopK.size(); i++) {
                KnowledgeEntry e = entryMap.get(entryTopK.get(i));
                System.out.printf("    #%d  id=%d  cos=%.4f  title=%s%n",
                        i+1, entryTopK.get(i),
                        entryScored.get(i).getValue(),
                        e != null ? e.getTitle() : "???");
            }

            // ===== 标注答案 =====
            SearchEval eval = evalMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SearchEval>()
                            .eq(SearchEval::getUserId, userId)
                            .eq(SearchEval::getQuery, query));
            if (eval != null) {
                System.out.println("\n  [Ground Truth] relevantIds = " + eval.getRelevantIds());
                // 找出这些 ID 对应的标题
                Set<Long> relIds = parseRelevantIds(eval.getRelevantIds());
                for (Long rid : relIds) {
                    KnowledgeEntry e = entryMap.get(rid);
                    System.out.printf("    id=%d  title=%s%n", rid, e != null ? e.getTitle() : "???");
                }
            }
        }
    }

    private Set<Long> parseRelevantIds(String json) {
        if (json == null || json.trim().isEmpty()) return Collections.emptySet();
        try {
            return new LinkedHashSet<>(cn.hutool.json.JSONUtil.parseArray(json).toList(Long.class));
        } catch (Exception e) { return Collections.emptySet(); }
    }
}
