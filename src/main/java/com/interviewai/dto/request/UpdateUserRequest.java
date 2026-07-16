package com.interviewai.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Email;
import javax.validation.constraints.Size;

/**
 * 修改个人信息请求参数
 */
@Data
@Schema(description = "修改个人信息请求")
public class UpdateUserRequest {

    @Size(max = 50, message = "昵称长度不能超过50")
    @Schema(description = "昵称", example = "张三")
    private String nickname;

    @Email(message = "邮箱格式不正确")
    @Schema(description = "邮箱", example = "zhangsan@example.com")
    private String email;

    @Size(max = 100, message = "求职意向长度不能超过100")
    @Schema(description = "求职意向", example = "Java后端开发")
    private String targetPosition;
}
