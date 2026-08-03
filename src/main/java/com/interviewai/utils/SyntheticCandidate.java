package com.interviewai.utils;

import lombok.extern.slf4j.Slf4j;

/**
 * 合成候选人 — 离线评测用，按质量档位模拟真实候选人作答
 * <p>
 * 非 Spring Bean（RagasMetrics 先例），由 {@code AgentInterviewEvalTest} 手动 new。
 * 档位 targetScore 即"该档应得的分数"，用作评分偏差基准。
 */
@Slf4j
public class SyntheticCandidate {

    /** 质量档位：targetScore = 该档候选人应得的面试分 */
    public enum QualityTier {
        GOOD(85, "基础扎实、表达自信",
                "回答准确全面，主动深入原理（如为什么这样设计、底层机制），有具体的项目案例和数据支撑，逻辑清晰、条理分明，可适当补充边界情况"),
        MID(70, "中等水平、点到为止",
                "回答基本正确，能说到关键点但不深入，停留在表面用法层面，很少展开原理，偶尔有小的含糊之处，但整体不至于答错"),
        POOR(50, "基础薄弱、含糊跑偏",
                "回答含糊其辞、抓不住重点，关键概念说不清楚或用错，经常跑题或只讲表面现象，缺少细节和实例，可能出现明显的知识性错误");

        public final int targetScore;
        public final String tierName;
        public final String instruction;

        QualityTier(int targetScore, String tierName, String instruction) {
            this.targetScore = targetScore;
            this.tierName = tierName;
            this.instruction = instruction;
        }
    }

    private final DeepSeekClient llm;

    public SyntheticCandidate(DeepSeekClient llm) {
        this.llm = llm;
    }

    /**
     * 按档位生成候选人回答。
     * <p>
     * 失败抛异常（fail-loud），由评测驱动捕获后跳过该场，不静默吞错。
     */
    public String generateAnswer(String question, String expectedPointsJson, QualityTier tier,
                                 String position, String difficulty) {
        String raw = llm.chat(
                PromptTemplate.buildCandidateSystemPrompt(),
                PromptTemplate.buildCandidateUserPrompt(question, expectedPointsJson,
                        tier.tierName, tier.instruction, position, difficulty),
                0.7);
        return DeepSeekClient.cleanJson(raw);
    }
}
