package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记语义分块实体 — 父子双层架构
 * <p>
 * PARENT: LLM 语义切分，存完整段落上下文，不存向量<br>
 * CHILD:  递归规则拆分子块，存向量用于检索<br>
 * 检索命中子块 → 返回所属父块完整内容
 */
@Data
@TableName("knowledge_chunk")
public class KnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属笔记ID */
    private Long entryId;

    /** 块序号（父块从0开始，子块在该父块内从0开始） */
    private Integer chunkIndex;

    /** 块文本 */
    private String content;

    /** 块向量（JSON数组，仅 CHILD 有值） */
    private String embedding;

    /** 块类型: PARENT=父块(上下文) | CHILD=子块(检索) */
    private String chunkType;

    /** 所属父块ID（仅 CHILD 有值） */
    private Long parentId;

    /** 是否为父块 */
    public boolean isParent() { return "PARENT".equals(chunkType); }

    /** 是否为子块 */
    public boolean isChild() { return "CHILD".equals(chunkType); }

    private LocalDateTime createdAt;
}
