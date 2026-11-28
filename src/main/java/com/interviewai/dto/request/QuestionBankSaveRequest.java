package com.interviewai.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * 题库维护请求 — 题目本体 + 各岗位的差异化设置
 */
@Data
@Schema(description = "题库题目保存请求")
public class QuestionBankSaveRequest {

    @NotBlank(message = "题目不能为空")
    @Size(max = 2000, message = "题目过长")
    @Schema(description = "题目内容", requiredMode = Schema.RequiredMode.REQUIRED)
    private String question;

    @NotBlank(message = "题型不能为空")
    @Schema(description = "题型 TECH_BASIC/PROJECT/SCENARIO/BEHAVIOR/RESUME_DEEP_DIVE/JD_GAP",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String questionType;

    @Schema(description = "知识点")
    private String knowledgePoint;

    @Schema(description = "难度 EASY/MEDIUM/HARD")
    private String difficulty;

    @Schema(description = "来源 PUBLIC_MATERIAL/EXPERIENCE/OFFICIAL_DOC/MODEL_COMMON")
    private String source;

    @Schema(description = "来源说明或链接")
    private String sourceRef;

    @Schema(description = "参考材料（评价依据）")
    private String referenceMaterial;

    @Schema(description = "状态 DRAFT/PUBLISHED/UNPUBLISHED，默认 DRAFT")
    private String status;

    @Valid
    @NotEmpty(message = "至少选择一个适用岗位")
    @Schema(description = "岗位差异化设置", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<PositionSetting> positions;

    @Data
    @Schema(description = "岗位下的考察设置")
    public static class PositionSetting {

        @NotBlank(message = "岗位编码不能为空")
        private String positionCode;

        /** 考察优先级：1 最高，3 补充 */
        private Integer priority;

        private String followUpDirection;

        /** 评分要点，JSON 数组字符串，如 ["拆解","取舍"] */
        private String scoringPoints;
    }
}
