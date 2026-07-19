package com.interviewai.dto.request;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * 创建笔记请求
 */
@Data
public class CreateKnowledgeRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题最多200字")
    private String title;

    @NotBlank(message = "内容不能为空")
    private String content;

    /** 分类: INTERVIEW_NOTE / RESUME_MATERIAL，默认 INTERVIEW_NOTE */
    private String category;

    /** 子分类（如: Java / 前端 / 算法） */
    private String subcategory;

    /** 来源链接 */
    private String sourceUrl;

    /** 是否公开，默认 0（私有） */
    private Integer isPublic;
}
