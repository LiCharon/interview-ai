package com.interviewai.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * 开始面试请求参数
 */
@Data
@Schema(description = "开始面试请求")
public class InterviewStartRequest {

    @NotBlank(message = "岗位不能为空")
    @Schema(description = "面试岗位", example = "Java后端开发", requiredMode = Schema.RequiredMode.REQUIRED)
    private String position;

    @Schema(description = "岗位编码 (JAVA_BACKEND/WEB_FRONTEND/AI_APP)", example = "JAVA_BACKEND")
    private String positionCode;

    @Schema(description = "生成 JD 是否已确认；真实 JD 无需确认", example = "true")
    private Boolean jdConfirmed;

    @Schema(description = "目标公司", example = "字节跳动")
    private String company;

    @NotBlank(message = "难度不能为空")
    @Schema(description = "难度 (EASY/MEDIUM/HARD)", example = "MEDIUM", requiredMode = Schema.RequiredMode.REQUIRED)
    private String difficulty;

    @NotBlank(message = "实习类型不能为空")
    @Schema(description = "实习类型 (DAILY_INTERN/TRANSFER_INTERN/FULLTIME)",
            example = "DAILY_INTERN", requiredMode = Schema.RequiredMode.REQUIRED)
    private String jobType;

    @NotNull(message = "题目数量不能为空")
    @Min(value = 3, message = "题目数量最少3题")
    @Max(value = 10, message = "题目数量最多10题")
    @Schema(description = "题目数量 (3-10)", example = "5", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer questionCount;

    @Schema(description = "侧重方向", example = "[\"java_basics\", \"mysql\", \"redis\"]")
    private List<String> focusAreas;

    @Size(max = 80, message = "专项训练主题最多 80 字")
    @Schema(description = "预生成题模式的可选专项训练主题", example = "缓存一致性")
    private String practiceTopic;

    @Schema(description = "岗位JD原文；真实 JD 可选，缺失时由前端先生成训练用 JD 并确认", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String jdContent;

    @NotBlank(message = "简历内容不能为空")
    @Schema(description = "简历文本内容", requiredMode = Schema.RequiredMode.REQUIRED)
    private String resumeContent;

    @Schema(description = "面试模式 (PIPELINE/AGENT)", example = "PIPELINE")
    private String mode = "PIPELINE";
}
