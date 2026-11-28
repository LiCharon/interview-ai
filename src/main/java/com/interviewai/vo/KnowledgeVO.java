package com.interviewai.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库笔记视图对象（前端展示用，不含 embedding）
 */
@Data
public class KnowledgeVO {

    private Long id;
    private Long userId;
    private String title;
    private String content;
    private String category;
    private String categoryName;
    private String subcategory;
    private String tags;
    private String sourceUrl;
    private Integer isPublic;
    private String aiSummary;
    private Integer viewCount;
    /** 公共发布状态：PUBLISHED / UNPUBLISHED / DRAFT */
    private String status;
    private Integer version;
    /** 发布到公共库的维护者 ID */
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** RAG 搜索时返回的相似度分数 */
    private Double similarityScore;

    /**
     * 分类中文名映射
     */
    public static String categoryToName(String category) {
        if ("RESUME_MATERIAL".equals(category)) {
            return "简历素材";
        }
        return "面试笔记";
    }
}
