package com.interviewai.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 题库题目视图 — 面向学生只读展示，附带当前岗位下的优先级与评分要点。
 */
@Data
@Schema(description = "题库题目")
public class QuestionBankItemVO {

    @Schema(description = "题库ID")
    private Long id;

    @Schema(description = "题目")
    private String question;

    @Schema(description = "题型")
    private String questionType;

    @Schema(description = "知识点")
    private String knowledgePoint;

    @Schema(description = "难度")
    private String difficulty;

    @Schema(description = "来源")
    private String source;

    @Schema(description = "来源说明")
    private String sourceRef;

    @Schema(description = "状态 DRAFT/PUBLISHED/UNPUBLISHED")
    private String status;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "当前岗位下的考察优先级，1 最高")
    private Integer priority;

    @Schema(description = "当前岗位下的追问方向")
    private String followUpDirection;

    @Schema(description = "当前岗位下的评分要点(JSON)")
    private String scoringPoints;
}
