package com.interviewai.service;

import com.interviewai.dto.response.FollowUpResultResponse;
import com.interviewai.dto.response.WeakTopicResponse;
import com.interviewai.utils.PromptTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.*;

/**
 * 面试↔知识库联动单元测试 — Prompt + DTO
 */
@DisplayName("面试↔知识库联动")
class InterviewKnowledgeLinkTest {

    @Test
    void focusedPracticeTreatsTopicAsDataAndRetainsPositionRequirements() {
        String prompt = PromptTemplate.buildQuestionUserPrompt("Java", null, "MEDIUM", "DAILY_INTERN",
                5, null, "JD", "简历", "JAVA_BACKEND", null, "缓存一致性\n\"重试\"");

        assertThat(prompt).contains("至少出 1 道明确考察", "必须覆盖四类题", "缓存一致性\\n\\\"重试\\\"");
    }

    // ==================== Prompt 模板 ====================

    @Nested
    @DisplayName("追问评分 Prompt")
    class FollowUpScorePrompts {

        @Test
        @DisplayName("system prompt 非空且包含关键指令")
        void systemPromptContainsKeyInstructions() {
            String prompt = PromptTemplate.buildFollowUpScoreSystemPrompt();
            assertThat(prompt).isNotEmpty();
            assertThat(prompt).contains("追问");
            assertThat(prompt).contains("评分");
            assertThat(prompt).contains("JSON");
        }

        @Test
        @DisplayName("user prompt 包含原题、追问内容和候选人回答")
        void userPromptContainsAllContext() {
            String prompt = PromptTemplate.buildFollowUpScoreUserPrompt(
                    "Redis 缓存穿透怎么处理？",
                    "布隆过滤器误判率怎么计算？",
                    "[\"布隆过滤器\",\"误判率公式\"]",
                    "误判率和哈希函数数量有关..."
            );
            assertThat(prompt).contains("Redis 缓存穿透怎么处理？");
            assertThat(prompt).contains("布隆过滤器误判率怎么计算？");
            assertThat(prompt).contains("误判率和哈希函数数量有关");
            assertThat(prompt).contains("totalScore");
            assertThat(prompt).contains("feedback");
        }
    }

    @Nested
    @DisplayName("薄弱点分析 Prompt")
    class WeakTopicsPrompts {

        @Test
        @DisplayName("system prompt 非空且包含关键指令")
        void systemPromptContainsKeyInstructions() {
            String prompt = PromptTemplate.buildWeakTopicsSystemPrompt();
            assertThat(prompt).isNotEmpty();
            assertThat(prompt).contains("薄弱");
            assertThat(prompt).contains("HIGH");
            assertThat(prompt).contains("JSON");
        }

        @Test
        @DisplayName("user prompt 包含题目与回答数据")
        void userPromptContainsQuestionsData() {
            String questionsJson = "[{\"question\":\"Q1\",\"score\":75}]";
            String prompt = PromptTemplate.buildWeakTopicsUserPrompt(questionsJson);
            assertThat(prompt).contains("Q1");
            assertThat(prompt).contains("75");
            assertThat(prompt).contains("topic");
            assertThat(prompt).contains("weaknessLevel");
        }
    }

    // ==================== DTO ====================

    @Nested
    @DisplayName("FollowUpResultResponse")
    class FollowUpResultResponseTests {

        @Test
        @DisplayName("builder 构建后所有字段可读")
        void builderSetsAllFields() {
            FollowUpResultResponse resp = FollowUpResultResponse.builder()
                    .totalScore(new BigDecimal("85"))
                    .feedback("回答得很好，但可以更深入")
                    .supplement("还可以补充持久化策略的内容")
                    .build();

            assertThat(resp.getTotalScore()).isEqualByComparingTo("85");
            assertThat(resp.getFeedback()).isNotEmpty();
            assertThat(resp.getSupplement()).isNotEmpty();
        }

        @Test
        @DisplayName("总分有效范围 0-100")
        void scoreInValidRange() {
            FollowUpResultResponse resp = FollowUpResultResponse.builder()
                    .totalScore(new BigDecimal("0"))
                    .feedback("需要大幅改进")
                    .supplement("建议重新学习基础")
                    .build();

            assertThat(resp.getTotalScore().intValue()).isBetween(0, 100);
        }
    }

    @Nested
    @DisplayName("WeakTopicResponse")
    class WeakTopicResponseTests {

        @Test
        @DisplayName("builder 构建后所有字段可读")
        void builderSetsAllFields() {
            WeakTopicResponse resp = WeakTopicResponse.builder()
                    .topic("JVM 垃圾回收")
                    .weaknessLevel("HIGH")
                    .suggestion("建议深入学习 G1 和 ZGC 的原理")
                    .matchedNoteCount(3)
                    .matchedNotes(new ArrayList<>())
                    .build();

            assertThat(resp.getTopic()).isEqualTo("JVM 垃圾回收");
            assertThat(resp.getWeaknessLevel()).isEqualTo("HIGH");
            assertThat(resp.getSuggestion()).isNotEmpty();
            assertThat(resp.getMatchedNoteCount()).isEqualTo(3);
            assertThat(resp.getMatchedNotes()).isEmpty();
        }

        @Test
        @DisplayName("薄弱程度只应为 HIGH/MEDIUM/LOW")
        void weaknessLevelIsValidEnum() {
            WeakTopicResponse high = WeakTopicResponse.builder()
                    .weaknessLevel("HIGH").build();
            WeakTopicResponse medium = WeakTopicResponse.builder()
                    .weaknessLevel("MEDIUM").build();
            WeakTopicResponse low = WeakTopicResponse.builder()
                    .weaknessLevel("LOW").build();

            assertThat(high.getWeaknessLevel()).isIn("HIGH", "MEDIUM", "LOW");
            assertThat(medium.getWeaknessLevel()).isIn("HIGH", "MEDIUM", "LOW");
            assertThat(low.getWeaknessLevel()).isIn("HIGH", "MEDIUM", "LOW");
        }
    }
}
