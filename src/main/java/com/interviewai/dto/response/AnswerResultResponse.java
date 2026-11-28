package com.interviewai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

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

    @Schema(description = "评分依据的公共资料编号（如「资料1」）；无资料依据时为模型通识")
    private String referenceBasis;

    /**
     * 场景题等岗位差异化维度的得分。
     * 为空表示该题走原有三维，前端按 correctness/depth/expression 展示。
     */
    @Schema(description = "维度得分明细（岗位×题型档位）")
    private List<DimensionScore> dimensions;

    @Data
    @Builder
    @Schema(description = "单个评分维度")
    public static class DimensionScore {
        @Schema(description = "维度字段名")
        private String key;
        @Schema(description = "维度中文名")
        private String label;
        @Schema(description = "得分")
        private Integer score;
        @Schema(description = "满分")
        private Integer max;
    }
}
