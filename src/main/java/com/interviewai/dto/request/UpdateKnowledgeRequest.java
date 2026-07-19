package com.interviewai.dto.request;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 更新笔记请求
 */
@Data
public class UpdateKnowledgeRequest {

    @NotNull(message = "笔记ID不能为空")
    private Long id;

    @Size(max = 200, message = "标题最多200字")
    private String title;

    private String content;

    private String category;

    private String subcategory;

    private String sourceUrl;

    /** 是否公开 */
    private Integer isPublic;
}
