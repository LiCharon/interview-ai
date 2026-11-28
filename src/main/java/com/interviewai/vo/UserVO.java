package com.interviewai.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 用户视图对象（不暴露密码等敏感字段）
 */
@Data
@Builder
@Schema(description = "用户信息")
public class UserVO {

    @Schema(description = "用户ID")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "昵称")
    private String nickname;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "头像URL")
    private String avatarUrl;

    @Schema(description = "求职意向")
    private String targetPosition;

    @Schema(description = "业务角色 STUDENT/MAINTAINER")
    private String role;
}
