package com.interviewai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * API Token 用量日志 — 每次 DeepSeek API 调用自动记录
 * <p>
 * 记录每次调用的 prompt/completion token 消耗，用于成本核算和性能分析。
 * 由 {@link com.interviewai.utils.DeepSeekClient} 内部自动写入。
 */
@Data
@TableName("api_usage_log")
public class ApiUsageLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联用户ID（系统级调用可为空，如 RAGAS 评估） */
    private Long userId;

    /** 调用方：类名.方法名，如 "AiService.generateQuestions" */
    private String caller;

    /** 调用用途枚举：QUESTION_GEN / ANSWER_SCORE / CHUNK / RAGAS_EVAL 等 */
    private String purpose;

    /** 模型名，如 "deepseek-v4-flash" */
    private String model;

    /** 输入 token 数（提示词 + 对话历史） */
    private Integer promptTokens;

    /** 输出 token 数（AI 生成的文本） */
    private Integer completionTokens;

    /** 总 token 数（prompt + completion） */
    private Integer totalTokens;

    /** API 调用耗时(毫秒) */
    private Integer durationMs;

    /** 是否成功: 1=成功, 0=失败（超时/异常） */
    private Integer success;

    private LocalDateTime createdAt;
}
