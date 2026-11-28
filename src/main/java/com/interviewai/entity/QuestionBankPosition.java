package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 题目与岗位关联 — 同一道题可归属多个岗位，
 * 每个岗位分别设置考察优先级、追问方向和评分要点。
 */
@Data
@TableName("question_bank_position")
public class QuestionBankPosition {

    /** 题库ID */
    private Long bankId;

    /** 岗位编码 */
    private String positionCode;

    /** 考察优先级: 1最高, 3补充 */
    private Integer priority;

    /** 该岗位的追问方向 */
    private String followUpDirection;

    /** 该岗位的评分要点 (JSON 数组) */
    private String scoringPoints;

    private LocalDateTime createdAt;
}
