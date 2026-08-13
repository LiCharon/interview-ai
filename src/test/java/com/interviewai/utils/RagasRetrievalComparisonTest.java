package com.interviewai.utils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.entity.SearchEval;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.mapper.SearchEvalMapper;
import com.interviewai.service.EmbeddingService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.vo.KnowledgeVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import lombok.extern.slf4j.Slf4j;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * RAGAS 检索对比测试：纯 Entry 级向量 vs 混合检索+精排，全部分组 + 多 K 值
 * <p>
 * 只比检索维度（ContextPrecision + ContextRecall），零 LLM token 消耗。
 * <p>
 * 自动遍历 search_eval 表中所有 evalGroup，每个 group 跑 K=[3,5,7,10]，
 * 最后输出跨分组汇总对比。
 * <p>
 * 触发：默认 @Disabled；手动开 = 删注解 → {@code mvn test -Dtest=RagasRetrievalComparisonTest}（需 dev 库 + 硅基流动 API），跑完恢复
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("dev")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("RAGAS 检索对比: 纯 Entry 向量 vs 混合+精排 (全分组)")
@Disabled("离线评测：需 dev 库 + 硅基流动 API。开启 = 删注解 → mvn test -Dtest=RagasRetrievalComparisonTest，跑完恢复")
class RagasRetrievalComparisonTest {

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private SearchEvalMapper searchEvalMapper;

    @Resource
    private EmbeddingService embeddingService;

    @Resource
    private HybridSearchService hybridSearchService;

    private static final int[] K_VALUES = {3, 5, 7, 10};

    private Long userId;

    @BeforeAll
    void findUser() {
        List<KnowledgeEntry> entries = knowledgeEntryMapper.selectList(null);
        List<SearchEval> evals = searchEvalMapper.selectList(null);

        Set<Long> embedUserIds = entries.stream()
                .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                .map(KnowledgeEntry::getUserId)
                .collect(Collectors.toSet());

        Set<Long> evalUserIds = evals.stream()
                .map(SearchEval::getUserId)
                .collect(Collectors.toSet());

        embedUserIds.retainAll(evalUserIds);
        userId = embedUserIds.isEmpty() ? 1L : embedUserIds.iterator().next();

        // mean pooling 重算所有 entry embedding
        int recomputed = embeddingService.recomputeAllEntryEmbeddings();
        log.info("Test user: userId={}, entry embeddings recomputed: {}", userId, recomputed);
    }

    @Test
    @DisplayName("全分组多 K 值对比")
    void compareAllGroups() {
        List<KnowledgeEntry> allEntries = knowledgeEntryMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<KnowledgeEntry>()
                        .eq(KnowledgeEntry::getUserId, userId));

        List<KnowledgeEntry> embedEntries = allEntries.stream()
                .filter(e -> e.getEmbedding() != null && !e.getEmbedding().isEmpty())
                .collect(Collectors.toList());

        // 获取所有 eval group
        List<String> groups = searchEvalMapper.selectList(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SearchEval>()
                                .eq(SearchEval::getUserId, userId)
                                .select(SearchEval::getEvalGroup))
                .stream().map(SearchEval::getEvalGroup).distinct().sorted().collect(Collectors.toList());

        if (embedEntries.isEmpty()) {
            log.error("No entries with embedding for user {}", userId);
            return;
        }
        if (groups.isEmpty()) {
            log.error("No eval data for user {}", userId);
            return;
        }

        log.info("Loaded: {} entries with embedding, {} eval groups: {}",
                embedEntries.size(), groups.size(), groups);

        // 存储每个 group 的结果
        Map<String, GroupResult> groupResults = new LinkedHashMap<>();

        for (String group : groups) {
            List<SearchEval> evalList = searchEvalMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SearchEval>()
                            .eq(SearchEval::getUserId, userId)
                            .eq(SearchEval::getEvalGroup, group));

            List<EvalRound> rounds = new ArrayList<>();
            for (SearchEval eval : evalList) {
                Set<Long> relevant = parseRelevantIds(eval.getRelevantIds());
                if (relevant.isEmpty()) continue;

                // Entry 向量全量排序 (一次 embedding)
                List<Long> entryFullList = entryVectorSearch(eval.getQuery(), embedEntries, embedEntries.size());

                // 混合检索 (每个 K 调一次)
                Map<Integer, List<Long>> hybridByK = new LinkedHashMap<>();
                for (int k : K_VALUES) {
                    List<KnowledgeVO> hybridResults = hybridSearchService.hybridSearch(
                            eval.getQuery(), userId, k);
                    hybridByK.put(k, hybridResults.stream()
                            .map(KnowledgeVO::getId).collect(Collectors.toList()));
                }
                rounds.add(new EvalRound(eval.getQuery(), relevant, entryFullList, hybridByK));
            }

            if (rounds.isEmpty()) continue;

            // 算 CP/CR
            Map<Integer, Double> entryCp = new LinkedHashMap<>();
            Map<Integer, Double> hybridCp = new LinkedHashMap<>();
            Map<Integer, Double> entryCr = new LinkedHashMap<>();
            Map<Integer, Double> hybridCr = new LinkedHashMap<>();

            for (int k : K_VALUES) {
                double ecp = 0, hcp = 0, ecr = 0, hcr = 0;
                for (EvalRound r : rounds) {
                    ecp += contextPrecision(r.relevant, topK(r.entryFullList, k), k);
                    hcp += contextPrecision(r.relevant, r.hybridByK.get(k), k);
                    ecr += contextRecall(r.relevant, topK(r.entryFullList, k), k);
                    hcr += contextRecall(r.relevant, r.hybridByK.get(k), k);
                }
                int n = rounds.size();
                entryCp.put(k, ecp / n);
                hybridCp.put(k, hcp / n);
                entryCr.put(k, ecr / n);
                hybridCr.put(k, hcr / n);
            }

            groupResults.put(group, new GroupResult(rounds.size(), entryCp, hybridCp, entryCr, hybridCr));
            log.info("Group [{}] done: {} queries", group, rounds.size());
        }

        // 输出跨分组汇总
        printCrossGroupSummary(groups, groupResults, K_VALUES);
    }

    @Test
    @DisplayName("改写版对比：Hybrid vs Hybrid+Rewrite vs Hybrid+Rewrite+HyDE @ K=5（生产路径）")
    void compareRewriteAtK5() {
        final int K = 5;

        List<String> groups = searchEvalMapper.selectList(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SearchEval>()
                                .eq(SearchEval::getUserId, userId)
                                .select(SearchEval::getEvalGroup))
                .stream().map(SearchEval::getEvalGroup).distinct().sorted().collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("================================================================================\n");
        sb.append("  Rewrite/HyDE Comparison @ K=5: Hybrid vs Hybrid+Rewrite vs Hybrid+Rewrite+HyDE\n");
        sb.append("================================================================================\n");

        double totalHybCr = 0, totalRwCr = 0, totalHydeCr = 0;
        double totalHybCp = 0, totalRwCp = 0, totalHydeCp = 0;
        int totalN = 0;

        for (String group : groups) {
            List<SearchEval> evalList = searchEvalMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SearchEval>()
                            .eq(SearchEval::getUserId, userId)
                            .eq(SearchEval::getEvalGroup, group));

            double hybCr = 0, rwCr = 0, hydeCr = 0, hybCp = 0, rwCp = 0, hydeCp = 0;
            int n = 0;
            for (SearchEval eval : evalList) {
                Set<Long> relevant = parseRelevantIds(eval.getRelevantIds());
                if (relevant.isEmpty()) continue;

                List<Long> hybIds = hybridSearchService.hybridSearch(eval.getQuery(), userId, K)
                        .stream().map(KnowledgeVO::getId).collect(Collectors.toList());
                List<Long> rwIds = hybridSearchService.hybridSearchWithRewrite(eval.getQuery(), userId, K)
                        .stream().map(KnowledgeVO::getId).collect(Collectors.toList());
                List<Long> hydeIds = hybridSearchService.hybridSearchWithHyde(eval.getQuery(), userId, K)
                        .stream().map(KnowledgeVO::getId).collect(Collectors.toList());

                hybCr += contextRecall(relevant, hybIds, K);
                rwCr += contextRecall(relevant, rwIds, K);
                hydeCr += contextRecall(relevant, hydeIds, K);
                hybCp += contextPrecision(relevant, hybIds, K);
                rwCp += contextPrecision(relevant, rwIds, K);
                hydeCp += contextPrecision(relevant, hydeIds, K);
                n++;
            }
            if (n == 0) continue;

            totalHybCr += hybCr; totalRwCr += rwCr; totalHydeCr += hydeCr;
            totalHybCp += hybCp; totalRwCp += rwCp; totalHydeCp += hydeCp;
            totalN += n;

            sb.append(String.format("  %-20s | %8.4f %8.4f %8.4f | %8.4f %8.4f %8.4f  [%dQ]\n",
                    group,
                    hybCp / n, rwCp / n, hydeCp / n,
                    hybCr / n, rwCr / n, hydeCr / n, n));
        }

        sb.append(String.format("  %-20s | %8.4f %8.4f %8.4f | %8.4f %8.4f %8.4f  [%dQ]\n",
                "TOTAL", totalHybCp / totalN, totalRwCp / totalN, totalHydeCp / totalN,
                totalHybCr / totalN, totalRwCr / totalN, totalHydeCr / totalN, totalN));
        sb.append("  Columns: Hybrid CP | +RW CP | +RW+HyDE CP | Hybrid CR | +RW CR | +RW+HyDE CR\n");
        sb.append("================================================================================\n");
        System.out.println(sb.toString());
    }

    // ==================== 检索方法 ====================

    private List<Long> entryVectorSearch(String query, List<KnowledgeEntry> candidates, int topK) {
        float[] queryEmb = embeddingService.embed(query);
        List<Map.Entry<Long, Double>> scored = new ArrayList<>();
        for (KnowledgeEntry entry : candidates) {
            float[] entryEmb = embeddingService.parseEmbedding(entry.getEmbedding());
            if (entryEmb == null) continue;
            double sim = embeddingService.cosineSimilarity(queryEmb, entryEmb);
            scored.add(new AbstractMap.SimpleEntry<>(entry.getId(), sim));
        }
        scored.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return scored.stream().limit(topK).map(Map.Entry::getKey).collect(Collectors.toList());
    }

    private List<Long> topK(List<Long> list, int k) {
        return list.stream().limit(k).collect(Collectors.toList());
    }

    // ==================== RAGAS 指标 ====================

    private double contextPrecision(Set<Long> relevant, List<Long> retrieved, int topK) {
        if (relevant == null || relevant.isEmpty()) return 0.0;
        if (retrieved == null || retrieved.isEmpty()) return 0.0;
        List<Long> top = retrieved.stream().limit(topK).collect(Collectors.toList());
        if (top.isEmpty()) return 0.0;
        double weightedSum = 0, weightSum = 0;
        int relSoFar = 0;
        for (int k = 0; k < top.size(); k++) {
            if (relevant.contains(top.get(k))) relSoFar++;
            double p = (double) relSoFar / (k + 1);
            double w = 1.0 / (k + 1);
            weightedSum += p * w;
            weightSum += w;
        }
        return weightSum > 0 ? weightedSum / weightSum : 0.0;
    }

    private double contextRecall(Set<Long> relevant, List<Long> retrieved, int topK) {
        if (relevant == null || relevant.isEmpty()) return 0.0;
        if (retrieved == null || retrieved.isEmpty()) return 0.0;
        long hit = retrieved.stream().limit(topK).filter(relevant::contains).count();
        return (double) hit / relevant.size();
    }

    private Set<Long> parseRelevantIds(String json) {
        if (json == null || json.trim().isEmpty()) return Collections.emptySet();
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            Set<Long> ids = new LinkedHashSet<>();
            for (int i = 0; i < arr.size(); i++) ids.add(arr.getLong(i));
            return ids;
        } catch (Exception e) {
            return Collections.emptySet();
        }
    }

    // ==================== 跨分组报告 ====================

    private void printCrossGroupSummary(List<String> groups, Map<String, GroupResult> results, int[] K_VALUES) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("================================================================================\n");
        sb.append("  RAGAS Cross-Group Comparison: Pure Entry Vector vs Hybrid+Rerank\n");
        sb.append("================================================================================\n");

        for (int k : K_VALUES) {
            sb.append(String.format("\n  --- K=%d ---\n", k));
            sb.append(String.format("  %-20s | %12s %12s | %12s %12s\n",
                    "Group", "Entry CP", "Hybrid CP", "Entry CR", "Hybrid CR"));
            sb.append(String.format("  %-20s-+-%12s-%12s-+-%12s-%12s\n",
                    "--------------------", "------------", "------------", "------------", "------------"));

            for (String group : groups) {
                GroupResult r = results.get(group);
                if (r == null) continue;
                double ecp = r.entryCp.get(k);
                double hcp = r.hybridCp.get(k);
                double ecr = r.entryCr.get(k);
                double hcr = r.hybridCr.get(k);
                double cpDelta = hcp - ecp;
                double crDelta = hcr - ecr;
                String cpMark = cpDelta > 0.01 ? "+" : cpDelta < -0.01 ? "-" : "=";
                String crMark = crDelta > 0.01 ? "+" : crDelta < -0.01 ? "-" : "=";
                sb.append(String.format("  %-20s | %8.4f(%s) %8.4f(%s) | %8.4f(%s) %8.4f(%s)  [%dQ]\n",
                        group,
                        ecp, cpMark, hcp, cpMark,
                        ecr, crMark, hcr, crMark,
                        r.queryCount));
            }
        }

        // 综合推荐
        sb.append("\n  === Best K Recommendation (by Hybrid CP+CR) ===\n");
        for (String group : groups) {
            GroupResult r = results.get(group);
            if (r == null) continue;
            int best = K_VALUES[0];
            double bestScore = 0;
            for (int k : K_VALUES) {
                double s = r.hybridCp.get(k) + r.hybridCr.get(k);
                if (s > bestScore) { bestScore = s; best = k; }
            }
            sb.append(String.format("  %-20s -> K=%d\n", group, best));
        }

        sb.append("\n  Legend: (+) Hybrid wins  (-) Entry wins  (=) tie  [nQ] = query count\n");
        sb.append("================================================================================\n");

        // 使用 System.out 避免 log 编码问题
        System.out.println(sb.toString());
    }

    // ==================== 内部类 ====================

    private static class EvalRound {
        final String query;
        final Set<Long> relevant;
        final List<Long> entryFullList;
        final Map<Integer, List<Long>> hybridByK;

        EvalRound(String q, Set<Long> rel, List<Long> efl, Map<Integer, List<Long>> hbk) {
            this.query = q; this.relevant = rel; this.entryFullList = efl; this.hybridByK = hbk;
        }
    }

    private static class GroupResult {
        final int queryCount;
        final Map<Integer, Double> entryCp, hybridCp, entryCr, hybridCr;

        GroupResult(int n, Map<Integer, Double> ecp, Map<Integer, Double> hcp,
                    Map<Integer, Double> ecr, Map<Integer, Double> hcr) {
            this.queryCount = n; this.entryCp = ecp; this.hybridCp = hcp;
            this.entryCr = ecr; this.hybridCr = hcr;
        }
    }
}
