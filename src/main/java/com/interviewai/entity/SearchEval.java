package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 检索质量评估标注数据
 */
@Data
@TableName("search_eval")
public class SearchEval {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 评估分组 */
    private String evalGroup;

    /** 搜索查询 */
    private String keyword;

    /** 标注的相关笔记ID列表 (JSON数组字符串) */
    private String relevantEntryIds;

    private LocalDateTime createdAt;
}
