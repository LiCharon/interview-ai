package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 个人知识库笔记实体
 */
@Data
@TableName("knowledge_entry")
public class KnowledgeEntry {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属用户ID */
    private Long userId;

    /** 笔记标题 */
    private String title;

    /** 笔记正文 (Markdown) */
    private String content;

    /** 分类: INTERVIEW_NOTE=面试笔记, RESUME_MATERIAL=简历素材 */
    private String category;

    /** 子分类 */
    private String subcategory;

    /** AI生成标签, 逗号分隔 */
    private String tags;

    /** 来源链接 */
    private String sourceUrl;

    /** 是否公开 */
    @TableField("is_public")
    private Integer isPublic;

    /** AI摘要 */
    private String aiSummary;

    /** 向量嵌入 (JSON浮点数组) */
    private String embedding;

    /** 浏览数 */
    private Integer viewCount;

    /** 状态 (PUBLISHED/UNPUBLISHED/DRAFT) */
    private String status;

    /** 版本号 */
    private Integer version;

    /** 发布到公共库的维护者ID */
    private Long createdBy;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}
