package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试记录实体
 */
@Data
@TableName("interview_record")
public class InterviewRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 面试岗位 */
    private String position;

    /** 岗位编码 (JAVA_BACKEND/WEB_FRONTEND/AI_APP)，旧记录为空 */
    private String positionCode;

    /** 目标公司 */
    private String company;

    /** 难度 (EASY/MEDIUM/HARD) */
    private String difficulty;

    /** 实习类型 (DAILY_INTERN/TRANSFER_INTERN/FULLTIME) */
    private String jobType;

    /** 侧重方向 (逗号分隔) */
    private String focusAreas;

    /** 岗位JD原文 */
    private String jdContent;

    /** JD 来源 (REAL/GENERATED/LEGACY) */
    private String jdSource;

    /** 生成 JD 是否已确认: 0=未确认, 1=已确认/无需确认 */
    private Integer jdConfirmed;

    /** 本场考察与评价依据快照(JSON) */
    private String examProfileSnapshot;

    /** 出题与评分提示词版本 */
    private String promptVersion;

    /** 简历文本 */
    private String resumeContent;

    /** 简历文件名 */
    private String resumeFilename;

    /** 题目总数 */
    private Integer questionCount;

    /** 各题平均分 */
    private BigDecimal avgScore;

    /** 状态 (IN_PROGRESS/COMPLETED/ABORTED) */
    private String status;

    /** 面试报告 (Markdown) */
    private String report;

    /** 薄弱知识点分析结果 (JSON) */
    private String weakTopicsJson;

    /** 面试模式 (PIPELINE/AGENT) */
    private String mode;

    /** Agent 状态机: AWAITING_ANSWER / EVALUATING / AWAITING_DECISION / COMPLETED */
    private String agentState;

    /** Agent对话历史 (JSON数组) */
    private String conversationHistory;

    /** 开始时间 */
    private LocalDateTime startedAt;

    /** 结束时间 */
    private LocalDateTime finishedAt;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
