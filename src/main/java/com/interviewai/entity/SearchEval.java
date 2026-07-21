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

    /** 用户ID */
    private Long userId;

    /** 评估分组 */
    private String evalGroup;

    /** 搜索查询 */
    private String query;

    /** 标注的相关笔记ID列表 (MySQL JSON类型) */
    private String relevantIds;

    private LocalDateTime createdAt;
}
