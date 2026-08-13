package com.interviewai.utils;

import java.util.List;

/**
 * 评测指标计算 — 纯静态无依赖，口径由 InterviewEvalMetricsTest 锁定
 * <p>
 * 所有方法自动剔除 {@link InterviewEvalJudge#FAILED}（-1）哨兵值；
 * 全部为哨兵或空输入时返回 NaN，由报告层兜底显示。
 */
public class InterviewEvalMetrics {

    private InterviewEvalMetrics() {
    }

    /** 均值（剔除 -1 哨兵） */
    public static double mean(List<Integer> values) {
        double sum = 0;
        int n = 0;
        for (Integer v : values) {
            if (v != null && v != InterviewEvalJudge.FAILED) {
                sum += v;
                n++;
            }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    /** 平均绝对误差：avg|actual - target|（剔除哨兵），越小越准 */
    public static double mae(List<Integer> actualScores, int target) {
        double sum = 0;
        int n = 0;
        for (Integer v : actualScores) {
            if (v != null && v != InterviewEvalJudge.FAILED) {
                sum += Math.abs(v - target);
                n++;
            }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    /** 命中率：|actual - target| <= tolerance 的占比（剔除哨兵） */
    public static double hitRate(List<Integer> actualScores, int target, int tolerance) {
        int hit = 0;
        int n = 0;
        for (Integer v : actualScores) {
            if (v != null && v != InterviewEvalJudge.FAILED) {
                n++;
                if (Math.abs(v - target) <= tolerance) hit++;
            }
        }
        return n == 0 ? Double.NaN : (double) hit / n;
    }

    /** 样本标准差（剔除哨兵，n<2 返回 NaN）：同一输入重复评分的散布，越小越稳 */
    public static double std(List<Integer> values) {
        double avg = mean(values);
        double sum = 0;
        int n = 0;
        for (Integer v : values) {
            if (v != null && v != InterviewEvalJudge.FAILED) {
                sum += Math.pow(v - avg, 2);
                n++;
            }
        }
        return n < 2 ? Double.NaN : Math.sqrt(sum / (n - 1));
    }

    /** 最大最小差（剔除哨兵，空输入返回 Integer.MIN_VALUE）：±3 分口径对应 max-min <= 6 */
    public static int maxMinDiff(List<Integer> values) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        int n = 0;
        for (Integer v : values) {
            if (v != null && v != InterviewEvalJudge.FAILED) {
                min = Math.min(min, v);
                max = Math.max(max, v);
                n++;
            }
        }
        return n == 0 ? Integer.MIN_VALUE : max - min;
    }
}
