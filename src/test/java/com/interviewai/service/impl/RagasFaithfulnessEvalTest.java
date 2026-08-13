package com.interviewai.service.impl;

import cn.hutool.json.JSONUtil;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.HybridSearchService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * RAGAS 四维评估 — Faithfulness / AnswerRelevancy / ContextPrecision / ContextRecall
 * <p>
 * 与 RagasRetrievalComparisonTest 互补：那个只测检索维度（零 LLM），
 * 本测试测端到端生成质量——回答是否忠实于检索到的上下文（防"召回高了但答案胡说"）。
 * <p>
 * 触发：默认 @Disabled；手动开 = 删注解 → {@code mvn test -Dtest=RagasFaithfulnessEvalTest}
 * （需 dev 库 + DeepSeek API，约 57 次答案生成 + claims 评估，跑完恢复）
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("dev")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("RAGAS 四维评估: 端到端生成质量（含 Faithfulness）")
@Disabled("离线评测：需 dev 库 + DeepSeek API。开启 = 删注解 → mvn test -Dtest=RagasFaithfulnessEvalTest，跑完恢复")
class RagasFaithfulnessEvalTest {

    @Resource
    private HybridSearchService hybridSearchService;

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    private Long userId;

    @BeforeAll
    void findUser() {
        List<KnowledgeEntry> entries = knowledgeEntryMapper.selectList(null);
        userId = entries.isEmpty() ? 1L : entries.get(0).getUserId();
        log.info("Eval user: userId={}", userId);
    }

    @Test
    @DisplayName("全分组四维评估（K=5，生成答案 + Faithfulness/AR）")
    void evalAllGroups() {
        final int K = 5;
        String[] groups = {"baseline", "hard-semantic", "mixed"};

        System.out.println("\n================================================================================");
        System.out.println("  RAGAS 4-Dim Evaluation @ K=5 (Hybrid path, generateAnswers=true)");
        System.out.println("================================================================================");

        for (String group : groups) {
            Map<String, Object> result = hybridSearchService.evalRagas(userId, group, K, true);
            System.out.println("\n--- Group: " + group + " ---");
            System.out.println(JSONUtil.toJsonPrettyStr(result));
        }

        System.out.println("\n================================================================================");
    }
}
