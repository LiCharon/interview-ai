package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记语义分块实体
 */
@Data
@TableName("knowledge_chunk")
public class KnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属笔记ID */
    private Long entryId;

    /** 块序号（从0开始） */
    private Integer chunkIndex;

    /** 块文本 */
    private String content;

    /** 块向量（JSON数组） */
    private String embedding;

    private LocalDateTime createdAt;
}
