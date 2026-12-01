package com.interviewai.utils;

import com.interviewai.common.ScoreProfile;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 岗位化改造后的提示词边界：
 * 旧签名必须逐字不变（历史报告口径不受影响），新签名才注入题库与四类题要求。
 */
@DisplayName("PromptTemplate 岗位化提示词")
class PromptTemplatePositionTest {

    private static final String[] BASE_ARGS = {
            "Java 后端", "字节跳动", "MEDIUM", "DAILY_INTERN"
    };

    @Nested
    @DisplayName("出题提示词")
    class QuestionPrompt {

        @Test
        @DisplayName("旧签名不注入题库，保持历史文本")
        void legacySignatureHasNoBankSection() {
            String prompt = PromptTemplate.buildQuestionUserPrompt(
                    BASE_ARGS[0], BASE_ARGS[1], BASE_ARGS[2], BASE_ARGS[3],
                    5, List.of("数据库"), "JD 内容", "简历内容");

            assertThat(prompt).doesNotContain("岗位已发布题库参考");
            assertThat(prompt).doesNotContain("SCENARIO(岗位场景)");
        }

        @Test
        @DisplayName("新签名注入岗位题库并要求覆盖四类题")
        void newSignatureInjectsBankAndFourTypes() {
            String digest = "- [SCENARIO/MEDIUM] 接口变慢如何定位（知识点：性能排查）\n";

            String prompt = PromptTemplate.buildQuestionUserPrompt(
                    BASE_ARGS[0], BASE_ARGS[1], BASE_ARGS[2], BASE_ARGS[3],
                    5, List.of("数据库"), "JD 内容", "简历内容",
                    "JAVA_BACKEND", digest);

            assertThat(prompt).contains("岗位已发布题库参考");
            assertThat(prompt).contains("接口变慢如何定位");
            assertThat(prompt).contains("SCENARIO(岗位场景)");
            assertThat(prompt).contains("不要原样照抄");
        }

        @Test
        @DisplayName("三题练习要求三种不同题型，且保留岗位场景题")
        void threeQuestionsDoNotRequireFourTypes() {
            String prompt = PromptTemplate.buildQuestionUserPrompt(
                    BASE_ARGS[0], BASE_ARGS[1], BASE_ARGS[2], BASE_ARGS[3],
                    3, null, "JD", "简历", "JAVA_BACKEND", null);

            assertThat(prompt).contains("选取三种", "SCENARIO 不少于 1 题").doesNotContain("必须覆盖四类题");
        }

        @Test
        @DisplayName("岗位编码为空时不追加四类题要求")
        void blankPositionCodeKeepsLegacyRequirements() {
            String prompt = PromptTemplate.buildQuestionUserPrompt(
                    BASE_ARGS[0], BASE_ARGS[1], BASE_ARGS[2], BASE_ARGS[3],
                    5, null, "JD", "简历", "", null);

            assertThat(prompt).doesNotContain("必须覆盖四类题");
        }
    }

    @Nested
    @DisplayName("评分提示词")
    class ScorePrompt {

        private ScoreProfile scenarioProfile() {
            return new ScoreProfile("JAVA_BACKEND:SCENARIO", 1, List.of(
                    new ScoreProfile.Dimension("decomposition", "问题拆解", 35, "是否分层定位"),
                    new ScoreProfile.Dimension("tradeoff", "方案取舍", 25, "是否说明代价"),
                    new ScoreProfile.Dimension("exception_handling", "异常处理", 40, "是否覆盖失败路径")
            ));
        }

        @Test
        @DisplayName("无档位时保持原有三维")
        void legacyScorePrompt() {
            String system = PromptTemplate.buildScoreSystemPrompt(null);
            String user = PromptTemplate.buildScoreUserPrompt("题", "[]", "答", null);

            assertThat(system).contains("正确性、深度、表达");
            assertThat(user).contains("correctness(0-40分)").contains("depth(0-30分)");
        }

        @Test
        @DisplayName("场景题档位替换维度并加入追问要求")
        void scenarioScorePrompt() {
            ScoreProfile profile = scenarioProfile();

            String system = PromptTemplate.buildScoreSystemPrompt(profile);
            String user = PromptTemplate.buildScoreUserPrompt("题", "[]", "答", profile);

            assertThat(system).contains("decomposition(0-35分)")
                    .contains("exception_handling(0-40分)")
                    .contains("followUpQuestion");
            assertThat(user).doesNotContain("correctness(0-40分)");
            assertThat(user).contains("\"decomposition\"");
        }
    }

    @Nested
    @DisplayName("评分资料注入")
    class ReferencePrompt {

        private static final String DIGEST = "资料1：排查顺序为网关→应用→DB→缓存，先分段计时再定位。";

        @Test
        @DisplayName("带资料时注入资料段并要求标注 referenceBasis")
        void referenceIsInjected() {
            String system = PromptTemplate.buildScoreSystemPromptWithReference(null);
            String user = PromptTemplate.buildScoreUserPromptWithReference(
                    "接口变慢怎么排查", "[]", "先看监控", null, DIGEST);

            assertThat(system).contains("参考资料使用要求")
                    .contains("不得编造资料中不存在的事实");
            assertThat(user).contains("【参考资料（来自公共题库")
                    .contains("资料1")
                    .contains("referenceBasis");
        }

        @Test
        @DisplayName("资料为空时与旧提示词逐字一致")
        void emptyReferenceFallsBack() {
            String legacy = PromptTemplate.buildScoreUserPrompt("题", "[]", "答", null);
            String withNull = PromptTemplate.buildScoreUserPromptWithReference("题", "[]", "答", null, null);
            String withBlank = PromptTemplate.buildScoreUserPromptWithReference("题", "[]", "答", null, "  ");

            assertThat(withNull).isEqualTo(legacy);
            assertThat(withBlank).isEqualTo(legacy);
        }

        @Test
        @DisplayName("追问评分同样注入资料，空资料回落旧文本")
        void followUpReferenceIsInjected() {
            String system = PromptTemplate.buildFollowUpScoreSystemPromptWithReference();
            String user = PromptTemplate.buildFollowUpScoreUserPromptWithReference(
                    "原题", "追问", "[]", "回答", DIGEST);
            String legacy = PromptTemplate.buildFollowUpScoreUserPrompt("原题", "追问", "[]", "回答");
            String fallback = PromptTemplate.buildFollowUpScoreUserPromptWithReference(
                    "原题", "追问", "[]", "回答", null);

            assertThat(system).contains("参考资料使用要求");
            assertThat(user).contains("【参考资料（来自公共题库").contains("referenceBasis");
            assertThat(fallback).isEqualTo(legacy);
        }
    }
}
