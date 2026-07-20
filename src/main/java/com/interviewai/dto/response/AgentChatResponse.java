package com.interviewai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Agent 对话响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Agent面试对话响应")
public class AgentChatResponse {

    @Schema(description = "面试记录ID")
    private Long recordId;

    @Schema(description = "本轮新增的展示消息")
    private List<ChatMessageVO> messages;

    @Schema(description = "面试状态", example = "IN_PROGRESS")
    private String status;

    @Schema(description = "总分（COMPLETED时返回）")
    private BigDecimal totalScore;

    /**
     * Agent 聊天消息 — 给前端渲染用的视图对象
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Agent聊天消息")
    public static class ChatMessageVO {

        @Schema(description = "角色: assistant / tool_result", example = "assistant")
        private String role;

        @Schema(description = "给用户看的文字内容")
        private String content;

        @Schema(description = "动作类型: ask_question / evaluate_answer / finish_interview")
        private String actionType;

        // ask_question 时填充
        @Schema(description = "题目ID（ask_question时返回）")
        private Long questionId;

        @Schema(description = "题目内容（ask_question时返回）")
        private String question;

        @Schema(description = "题目类型（ask_question时返回）")
        private String questionType;

        // evaluate_answer 时填充
        @Schema(description = "评分（evaluate_answer时返回）")
        private BigDecimal score;

        @Schema(description = "正确性得分 0-40")
        private Integer correctness;

        @Schema(description = "深度得分 0-30")
        private Integer depth;

        @Schema(description = "表达得分 0-30")
        private Integer expression;

        @Schema(description = "AI反馈")
        private String feedback;

        @Schema(description = "补充知识点")
        private String supplement;

        @Schema(description = "追问内容（可能为null）")
        private String followUpQuestion;
    }
}
