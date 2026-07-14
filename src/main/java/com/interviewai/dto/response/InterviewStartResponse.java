package com.interviewai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 开始面试响应
 */
@Data
@Builder
@Schema(description = "开始面试响应")
public class InterviewStartResponse {

    @Schema(description = "面试记录ID")
    private Long recordId;

    @Schema(description = "题目列表")
    private List<QuestionItem> questions;

    @Data
    @Builder
    @Schema(description = "题目项（不含期望得分点，评分时才用）")
    public static class QuestionItem {
        @Schema(description = "题目ID")
        private Long questionId;

        @Schema(description = "题号")
        private Integer order;

        @Schema(description = "题目内容")
        private String question;

        @Schema(description = "题型")
        private String type;
    }
}
