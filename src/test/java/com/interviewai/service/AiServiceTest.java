package com.interviewai.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.interviewai.common.BusinessException;
import com.interviewai.utils.DeepSeekClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * AiService 单元测试 — 核心 AI 编排逻辑
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AiService - AI 编排服务")
class AiServiceTest {

    @Mock
    private DeepSeekClient deepSeekClient;

    @InjectMocks
    private AiService aiService;

    // ==================== 出题 ====================

    @Nested
    @DisplayName("generateQuestions - AI 出题")
    class GenerateQuestions {

        @Test
        @DisplayName("正常返回题目列表")
        void shouldParseValidResponse() {
            // given — AI 返回合法 JSON 数组
            String aiJson = "["
                    + "{\"question\":\"你的项目用了Redis，说说缓存穿透怎么处理？\",\"type\":\"RESUME_DEEP_DIVE\",\"expectedPoints\":[\"布隆过滤器\",\"空值缓存\",\"互斥锁\"]},"
                    + "{\"question\":\"JD要求分布式经验但你简历没写，你怎么理解CAP？\",\"type\":\"JD_GAP\",\"expectedPoints\":[\"一致性\",\"可用性\",\"分区容错\",\"BASE理论\"]}"
                    + "]";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7))).thenReturn(aiJson);

            // when
            JSONArray result = aiService.generateQuestions(
                    "Java后端开发", "字节跳动", "MEDIUM", "DAILY_INTERN",
                    5, List.of("Java基础", "Redis"), "JD内容...", "简历内容..."
            );

            // then
            assertThat(result).isNotNull();
            assertThat(result.size()).isEqualTo(2);
            assertThat(result.getJSONObject(0).getStr("question")).contains("Redis");
        }

        @Test
        @DisplayName("AI 返回非 JSON → 抛 AI_RESPONSE_FORMAT_ERROR")
        void shouldThrowOnInvalidJson() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn("抱歉，我无法生成题目...");

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "EASY", "FULLTIME",
                    3, List.of(), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }

        @Test
        @DisplayName("AI 返回空数组 → 抛异常")
        void shouldThrowOnEmptyArray() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7))).thenReturn("[]");

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "EASY", "DAILY_INTERN",
                    5, List.of(), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("未生成题目");
        }
    }

    // ==================== 评分 ====================

    @Nested
    @DisplayName("scoreAnswer - AI 评分")
    class ScoreAnswer {

        @Test
        @DisplayName("正常评分返回结构化结果")
        void shouldParseValidScore() {
            // given
            String scoreJson = "{"
                    + "\"totalScore\":85,\"correctness\":35,\"depth\":25,\"expression\":25,"
                    + "\"feedback\":\"回答准确，逻辑清晰\",\"supplement\":\"未提到缓存预热\",\"followUpQuestion\":null"
                    + "}";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3))).thenReturn(scoreJson);

            // when
            JSONObject result = aiService.scoreAnswer(
                    "Redis缓存穿透是什么？", "[\"布隆过滤器\",\"空值缓存\"]", "缓存穿透是指..."

            );

            // then
            assertThat(result.getInt("totalScore")).isEqualTo(85);
            assertThat(result.getInt("correctness")).isEqualTo(35);
            assertThat(result.getStr("feedback")).isNotEmpty();
        }

        @Test
        @DisplayName("AI 返回非 JSON → 抛格式异常")
        void shouldThrowOnInvalidJson() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn("这是一个不错的回答...");

            assertThatThrownBy(() -> aiService.scoreAnswer("题?", "[]", "答。"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }
    }

    // ==================== 边界值 ====================

    @Nested
    @DisplayName("边界值")
    class EdgeCases {

        @Test
        @DisplayName("JD/简历为空仍正常传参（由 Controller 层校验）")
        void shouldAcceptEmptyContent() {
            String aiJson = "[{\"question\":\"自我介绍\",\"type\":\"BEHAVIOR\",\"expectedPoints\":[\"表达能力\"]}]";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7))).thenReturn(aiJson);

            JSONArray result = aiService.generateQuestions(
                    "产品经理", "", "MEDIUM", "DAILY_INTERN",
                    3, List.of(), "", ""
            );

            assertThat(result).hasSize(1);
        }

        @Test
        @DisplayName("focusAreas 为 null 不抛 NPE")
        void shouldHandleNullFocusAreas() {
            String aiJson = "[{\"question\":\"Q1\",\"type\":\"BEHAVIOR\",\"expectedPoints\":[\"P1\"]}]";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7))).thenReturn(aiJson);

            assertThatCode(() -> aiService.generateQuestions(
                    "运营", null, "EASY", "FULLTIME", 3, null, "JD", "简历"
            )).doesNotThrowAnyException();
        }
    }
}
