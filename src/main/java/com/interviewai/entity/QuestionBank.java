package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公共题库 — 由资料维护者维护，学生只读。
 * 题目与岗位的差异（优先级、追问方向、评分要点）在 question_bank_position 里。
 */
@Data
@TableName("question_bank")
public class QuestionBank {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 题目内容 */
    private String question;

    /** 题型 (TECH_BASIC/PROJECT/SCENARIO/BEHAVIOR/RESUME_DEEP_DIVE/JD_GAP) */
    private String questionType;

    /** 知识点 */
    private String knowledgePoint;

    /** 难度 (EASY/MEDIUM/HARD) */
    private String difficulty;

    /** 来源 (PUBLIC_MATERIAL/EXPERIENCE/OFFICIAL_DOC/MODEL_COMMON) */
    private String source;

    /** 来源说明或链接 */
    private String sourceRef;

    /** 参考材料 */
    private String referenceMaterial;

    /** 状态 (DRAFT/PUBLISHED/UNPUBLISHED) */
    private String status;

    /** 版本号 */
    private Integer version;

    /** 创建者用户ID，系统种子为空 */
    private Long createdBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
