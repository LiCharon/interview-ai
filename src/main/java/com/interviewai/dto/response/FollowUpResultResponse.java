package com.interviewai.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 追问评分结果
 */
@Data
@Builder
@Schema(description = "追问评分结果")
public class FollowUpResultResponse {

    @Schema(description = "追问得分 (0-100)")
    private BigDecimal totalScore;

    @Schema(description = "AI反馈")
    private String feedback;

    @Schema(description = "补充知识点/参考回答")
    private String supplement;
}
