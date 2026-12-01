package com.interviewai.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试详情视图 — 包含面试记录本身 + 所有题目的完整信息
 */
@Data
@Builder
@Schema(description = "面试详情")
public class InterviewDetailVO {

    // ===== 面试记录信息 =====
    @Schema(description = "记录ID")
    private Long recordId;

    @Schema(description = "面试岗位")
    private String position;

    @Schema(description = "岗位编码，旧记录为空")
    private String positionCode;

    @Schema(description = "本场专项训练主题，普通练习为空")
    private String practiceTopic;

    @Schema(description = "面试模式 (PIPELINE/AGENT)")
    private String mode;

    @Schema(description = "JD 来源 (REAL/GENERATED/LEGACY)")
    private String jdSource;

    @Schema(description = "出题与评分提示词版本")
    private String promptVersion;

    @Schema(description = "目标公司")
    private String company;

    @Schema(description = "难度")
    private String difficulty;

    @Schema(description = "实习类型")
    private String jobType;

    @Schema(description = "题目总数")
    private Integer questionCount;

    @Schema(description = "已答题数")
    private Integer answeredCount;

    @Schema(description = "当前总分")
    private BigDecimal avgScore;

    @Schema(description = "状态 (IN_PROGRESS/COMPLETED/ABORTED)")
    private String status;

    @Schema(description = "面试报告 (Markdown)")
    private String report;

    @Schema(description = "开始时间")
    private LocalDateTime startedAt;

    @Schema(description = "结束时间")
    private LocalDateTime finishedAt;

    // ===== 题目列表 =====
    @Schema(description = "题目列表")
    private List<QuestionDetailVO> questions;

    // ===== 嵌套类：每道题的完整信息 =====
    @Data
    @Builder
    @Schema(description = "题目详情")
    public static class QuestionDetailVO {

        @Schema(description = "题目ID")
        private Long questionId;

        @Schema(description = "题号")
        private Integer order;

        @Schema(description = "题目内容")
        private String question;

        @Schema(description = "题型")
        private String type;

        @Schema(description = "依据来源 (RESUME/PUBLIC_MATERIAL/MODEL_COMMON/LEGACY)")
        private String source;

        @Schema(description = "知识点")
        private String knowledgePoint;

        @Schema(description = "出题时保存的评分档位")
        private String scoreProfile;

        @Schema(description = "模型评分时返回的参考依据")
        private String referenceBasis;

        @Schema(description = "该题评分时实际传入的公开资料摘要快照")
        private String referenceDigest;

        @Schema(description = "本题已保存的评分维度")
        private List<ReportDimensionScore> dimensions;

        @Schema(description = "用户回答（null=未作答）")
        private String userAnswer;

        @Schema(description = "得分（null=未评分）")
        private BigDecimal score;

        @Schema(description = "AI反馈")
        private String feedback;

        @Schema(description = "补充知识点")
        private String supplement;

        @Schema(description = "AI追问")
        private String followUpQuestion;

        @Schema(description = "完整追问链 (JSON数组)，含第2层及后续")
        private String followUps;
    }

    @Data
    @Builder
    public static class ReportDimensionScore {
        private String key;
        private String label;
        private BigDecimal score;
        private int max;
    }
}
