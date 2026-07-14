package com.interviewai.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 提交回答请求参数
 */
@Data
@Schema(description = "提交回答请求")
public class AnswerSubmitRequest {

    @NotBlank(message = "回答内容不能为空")
    @Schema(description = "用户回答内容", requiredMode = Schema.RequiredMode.REQUIRED)
    private String answer;
}
