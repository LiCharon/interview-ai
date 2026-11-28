package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 面试题目实体
 */
@Data
@TableName("interview_question")
public class InterviewQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 面试记录ID */
    private Long recordId;

    /** 题目内容 */
    private String question;

    /** 题型 (RESUME_DEEP_DIVE/JD_GAP/TECH_BASIC/PROJECT/SCENARIO/BEHAVIOR) */
    private String questionType;

    /** 来源题库ID，纯生成题为空 */
    private Long bankId;

    /** 依据来源 (RESUME/PUBLIC_MATERIAL/MODEL_COMMON/LEGACY) */
    private String source;

    /** 知识点 */
    private String knowledgePoint;

    /** 评分维度档位标识，如 JAVA_BACKEND:SCENARIO */
    private String scoreProfile;

    /** AI期望得分点 (JSON数组) */
    private String expectedPoints;

    /** 用户回答 */
    private String userAnswer;

    /** 得分 */
    private BigDecimal score;

    /** 评分明细JSON (correctness/depth/expression) */
    private String scoreBreakdown;

    /** AI反馈 */
    private String feedback;

    /** 补充知识点/参考回答 */
    private String supplement;

    /** AI追问 */
    private String followUpQuestion;

    /** 追问回答 */
    private String followUpAnswer;

    /** 追问得分 */
    private BigDecimal followUpScore;

    /** 追问AI反馈 */
    private String followUpFeedback;

    /** 追问回答时间 */
    private LocalDateTime followUpAnsweredAt;

    /** 完整追问链 (JSON数组) [{question,answer,score,feedback},...] — Agent 模式第 2 层起写入 */
    private String followUps;

    /** 题号 */
    private Integer questionOrder;

    /** 回答时间 */
    private LocalDateTime answeredAt;

    /** 创建时间 */
    private LocalDateTime createdAt;
}
