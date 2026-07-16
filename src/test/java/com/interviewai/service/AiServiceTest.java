package com.interviewai.service;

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
 * AiService 单元测试
 * <p>
 * 每个测试编码"为什么这个行为重要"——失败意味着业务后果，而非代码重构。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AiService")
class AiServiceTest {

    @Mock
    private DeepSeekClient deepSeekClient;

    @InjectMocks
    private AiService aiService;

    // ==================== 出题 ====================

    @Nested
    @DisplayName("generateQuestions")
    class GenerateQuestions {

        @Test
        @DisplayName("AI 返回缺少 question/type/expectedPoints→拒绝：InterviewServiceImpl.startInterview "
                + "逐题 getStr/getJSONArray 取值后插入数据库，"
                + "任一字段为 null 都导致 NPE 或数据库脏数据")
        void rejectsQuestionMissingRequiredFields() {
            String partialJson = "["
                    + "{\"question\":\"说说你的项目\"},"  // 缺 type 和 expectedPoints
                    + "{\"question\":\"Q2\",\"type\":\"BEHAVIOR\",\"expectedPoints\":[\"沟通\"]}"
                    + "]";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn(partialJson);

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "MEDIUM", "DAILY_INTERN",
                    3, List.of("Redis"), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }

        @Test
        @DisplayName("AI 返回空数组→拒绝：0 题面试会创建 questionCount=0 的记录，"
                + "用户进入面试后无题可答，成为幽灵面试")
        void rejectsEmptyQuestionListToPreventGhostInterview() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn("[]");

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "EASY", "DAILY_INTERN",
                    5, List.of(), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("未生成题目");
        }

        @Test
        @DisplayName("AI 返回对象而非数组→拒绝：如 AI 返回 {questions:[...]}，"
                + "JSONUtil.parseArray 可能静默返回空数组或抛非预期异常，"
                + "无论哪种都会导致面试启动失败但错误信息误导")
        void rejectsObjectInsteadOfArray() {
            // AI 常见错误：返回包装对象而非裸数组
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn("{\"questions\":[{\"question\":\"Q1\",\"type\":\"BEHAVIOR\",\"expectedPoints\":[\"P1\"]}]}");

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "MEDIUM", "DAILY_INTERN",
                    3, List.of(), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }

        @Test
        @DisplayName("AI 返回非 JSON 文本→拒绝：如 AI 输出'抱歉无法生成'等自由文本，"
                + "不拦截会导致用户看到无意义的 JSON 解析错误而非友好的业务提示")
        void rejectsFreeTextInsteadOfJson() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn("抱歉，我无法根据提供的信息生成面试题...");

            assertThatThrownBy(() -> aiService.generateQuestions(
                    "Java", "字节", "EASY", "FULLTIME",
                    3, List.of(), "JD...", "简历..."
            ))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }
    }

    // ==================== 评分 ====================

    @Nested
    @DisplayName("scoreAnswer")
    class ScoreAnswer {

        @Test
        @DisplayName("正常评分→返回结构化结果：totalScore/correctness/depth/expression 缺一不可，"
                + "缺少任意字段导致 submitAnswer.setScore() 时 NPE，"
                + "面试记录永久卡在 IN_PROGRESS 无法结束")
        void returnsCompleteScoreStructure() {
            String scoreJson = "{"
                    + "\"totalScore\":85,\"correctness\":35,\"depth\":25,\"expression\":25,"
                    + "\"feedback\":\"逻辑清晰\",\"supplement\":\"未提缓存预热\","
                    + "\"followUpQuestion\":null"
                    + "}";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn(scoreJson);

            JSONObject result = aiService.scoreAnswer(
                    "Redis缓存穿透是什么？", "[\"布隆过滤器\",\"空值缓存\"]", "缓存穿透是指...");

            // 每个字段都被 InterviewServiceImpl 直接 getInt/getStr，
            // 任何缺失都会导致 NPE
            assertThat(result.getInt("totalScore")).isNotNull();
            assertThat(result.getInt("correctness")).isNotNull();
            assertThat(result.getInt("depth")).isNotNull();
            assertThat(result.getInt("expression")).isNotNull();
            assertThat(result.getStr("feedback")).isNotEmpty();
        }

        @Test
        @DisplayName("AI 返回非 JSON→拒绝：评分结果无法解析会导致 submitAnswer 静默失败，"
                + "用户的回答丢失且无任何反馈")
        void rejectsFreeTextInsteadOfJson() {
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn("这是一个不错的回答，我打85分...");

            assertThatThrownBy(() -> aiService.scoreAnswer("题?", "[]", "答。"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("格式异常");
        }

        @Test
        @DisplayName("边界分 0 和 100 合法→0 分是答非所问的极端情况，"
                + "100 分是完美回答，两者都是有效的评估结果不应被拦截")
        void acceptsBoundaryScores() {
            String score0 = "{"
                    + "\"totalScore\":0,\"correctness\":0,\"depth\":0,\"expression\":0,"
                    + "\"feedback\":\"回答完全错误\",\"supplement\":\"\","
                    + "\"followUpQuestion\":null"
                    + "}";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn(score0);
            assertThatCode(() -> aiService.scoreAnswer("题?", "[]", "全错"))
                    .doesNotThrowAnyException();

            String score100 = "{"
                    + "\"totalScore\":100,\"correctness\":40,\"depth\":30,\"expression\":30,"
                    + "\"feedback\":\"完美\",\"supplement\":\"\","
                    + "\"followUpQuestion\":null"
                    + "}";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn(score100);
            assertThatCode(() -> aiService.scoreAnswer("题?", "[]", "完美"))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("AI 返回评分超出 0-100→拒绝：submitAnswer 将分数写入数据库，"
                + "finishInterview 用它计算平均分——"
                + "一个 9999 分的异常值会让最终报告总分完全失真")
        void rejectsOutOfRangeScore() {
            String scoreJson = "{"
                    + "\"totalScore\":9999,\"correctness\":5000,\"depth\":3000,"
                    + "\"expression\":1999,\"feedback\":\"异常高分\","
                    + "\"supplement\":\"\",\"followUpQuestion\":null"
                    + "}";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.3)))
                    .thenReturn(scoreJson);

            assertThatThrownBy(() -> aiService.scoreAnswer("题?", "[]", "答。"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("评分结果异常");
        }
    }

    // ==================== 防御性边界 ====================

    @Nested
    @DisplayName("防御性")
    class Defensive {

        @Test
        @DisplayName("focusAreas 为 null 不抛 NPE：PromptTemplate 拼接时需判空，"
                + "null 传入 String.join 会直接抛 NPE 导致面试创建失败")
        void handlesNullFocusAreasWithoutNpe() {
            String aiJson = "[{\"question\":\"Q1\",\"type\":\"BEHAVIOR\",\"expectedPoints\":[\"P1\"]}]";
            when(deepSeekClient.chat(anyString(), anyString(), eq(0.7)))
                    .thenReturn(aiJson);

            // 此断言确认调用不抛异常，但注意：PromptTemplate.buildQuestionUserPrompt
            // 中有 `if (focusAreas != null && !focusAreas.isEmpty())` 守卫。
            // 如果守卫被误删，本测试会因 NPE 失败——这正是它的价值。
            assertThatCode(() -> aiService.generateQuestions(
                    "运营", null, "EASY", "FULLTIME",
                    3, null, "JD", "简历"
            )).doesNotThrowAnyException();
        }
    }
}
