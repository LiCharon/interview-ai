package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 岗位字典 — 课设锁定 Java 后端、Web 前端、AI 应用开发三个岗位
 */
@Data
@TableName("job_position")
public class JobPosition {

    /** 岗位编码 (JAVA_BACKEND/WEB_FRONTEND/AI_APP) */
    @TableId
    private String code;

    /** 岗位名称 */
    private String name;

    /** 训练内容概述 */
    private String description;

    /** 展示顺序 */
    private Integer sortNo;

    /** 是否启用: 0=停用, 1=启用 */
    private Integer isEnabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
