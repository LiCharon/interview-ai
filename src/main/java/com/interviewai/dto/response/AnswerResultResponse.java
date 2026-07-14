package com.interviewai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 提交回答后的评分结果
 */
@Data
@Builder
@Schema(description = "回答评分结果")
public class AnswerResultResponse {

    @Schema(description = "总分")
    private BigDecimal totalScore;

    @Schema(description = "正确性得分 (0-40)")
    private Integer correctness;

    @Schema(description = "深度得分 (0-30)")
    private Integer depth;

    @Schema(description = "表达得分 (0-30)")
    private Integer expression;

    @Schema(description = "AI反馈")
    private String feedback;

    @Schema(description = "补充知识点")
    private String supplement;

    @Schema(description = "AI追问（null表示无追问）")
    private String followUpQuestion;
}
