package com.interviewai.common;

import lombok.Getter;

import java.util.List;

/**
 * 评分维度档位 — 由「岗位 × 题型」决定。
 * <p>
 * 例：JAVA_BACKEND:SCENARIO 的维度是问题拆解、方案取舍、异常处理；
 * WEB_FRONTEND:SCENARIO 换成问题拆解、状态与时序、交互边界。
 * 未命中任何档位时返回 null，评分回落到原来的 正确性/深度/表达 三维。
 */
@Getter
public class ScoreProfile {

    /** 档位标识，写入 interview_question.score_profile */
    private final String code;

    /** 档位版本，维度或权重调整时自增 */
    private final int version;

    /** 维度列表，max 之和为 100 */
    private final List<Dimension> dimensions;

    public ScoreProfile(String code, int version, List<Dimension> dimensions) {
        this.code = code;
        this.version = version;
        this.dimensions = dimensions;
    }

    @Getter
    public static class Dimension {
        /** 模型返回 JSON 里的字段名 */
        private final String key;
        /** 展示用中文名 */
        private final String label;
        /** 该维度满分 */
        private final int max;
        /** 评分说明，拼进提示词 */
        private final String hint;

        public Dimension(String key, String label, int max, String hint) {
            this.key = key;
            this.label = label;
            this.max = max;
            this.hint = hint;
        }
    }
}
