package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 面经实体
 */
@Data
@TableName("interview_experience")
public class InterviewExperience {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 公司名 */
    private String company;

    /** 岗位 */
    private String position;

    /** 实习类型 */
    private String jobType;

    /** 面经标题 */
    private String title;

    /** 面经正文 (Markdown) */
    private String content;

    /** 来源 */
    private String source;

    /** 标签 (逗号分隔) */
    private String tags;

    /** 面试题列表 (JSON) */
    private String questionsJson;

    /** 难度 (EASY/MEDIUM/HARD) */
    private String difficultyLevel;

    /** 浏览数 */
    private Integer viewCount;

    /** 状态 (PUBLISHED/UNPUBLISHED/DRAFT) */
    private String status;

    /** 版本号 */
    private Integer version;

    /** 发布者用户ID */
    private Long createdBy;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
