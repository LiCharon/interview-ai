package com.interviewai.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 题库题目详情 — 供维护者编辑时回填，包含全部岗位设置。
 */
@Data
@Schema(description = "题库题目详情")
public class QuestionBankDetailVO {

    private Long id;
    private String question;
    private String questionType;
    private String knowledgePoint;
    private String difficulty;
    private String source;
    private String sourceRef;
    private String referenceMaterial;
    private String status;
    private Integer version;
    private List<PositionSettingVO> positions;

    @Data
    @Schema(description = "岗位下的考察设置")
    public static class PositionSettingVO {
        private String positionCode;
        private Integer priority;
        private String followUpDirection;
        private String scoringPoints;
    }
}
