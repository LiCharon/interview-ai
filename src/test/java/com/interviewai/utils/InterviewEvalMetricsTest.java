package com.interviewai.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 评测指标口径锁定 — 改了 InterviewEvalMetrics 算法，这里必须同步改，否则报告数字失去可比性
 */
class InterviewEvalMetricsTest {

    @Test
    @DisplayName("MAE：实际分与目标分的平均绝对差")
    void mae() {
        List<Integer> scores = Arrays.asList(80, 90, 70);
        assertEquals(6.667, InterviewEvalMetrics.mae(scores, 80), 0.001);
    }

    @Test
    @DisplayName("MAE：-1 哨兵剔除，不计入分母")
    void maeSkipsSentinel() {
        List<Integer> scores = Arrays.asList(InterviewEvalJudge.FAILED, 90, 70);
        assertEquals(10.0, InterviewEvalMetrics.mae(scores, 80), 0.001);
    }

    @Test
    @DisplayName("MAE：全为哨兵返回 NaN 而非除零异常")
    void maeAllSentinel() {
        List<Integer> scores = Arrays.asList(InterviewEvalJudge.FAILED, InterviewEvalJudge.FAILED);
        assertTrue(Double.isNaN(InterviewEvalMetrics.mae(scores, 80)));
    }

    @Test
    @DisplayName("命中率：|实际-目标|<=10 的占比，边界值算命中")
    void hitRate() {
        List<Integer> scores = Arrays.asList(75, 85, 95, 70);
        assertEquals(0.75, InterviewEvalMetrics.hitRate(scores, 80, 10), 0.001);
    }

    @Test
    @DisplayName("mean：剔除哨兵取均值")
    void mean() {
        List<Integer> values = Arrays.asList(InterviewEvalJudge.FAILED, 60, 80, 100);
        assertEquals(80.0, InterviewEvalMetrics.mean(values), 0.001);
    }

    @Test
    @DisplayName("空输入返回 NaN 而非异常")
    void emptyInputs() {
        assertTrue(Double.isNaN(InterviewEvalMetrics.mean(Collections.emptyList())));
        assertTrue(Double.isNaN(InterviewEvalMetrics.mae(Collections.emptyList(), 70)));
        assertTrue(Double.isNaN(InterviewEvalMetrics.hitRate(Collections.emptyList(), 70, 10)));
    }

    @Test
    @DisplayName("std：样本标准差（n-1），实测样本 [85,87,87,88,87] → 1.095")
    void std() {
        List<Integer> scores = Arrays.asList(85, 87, 87, 88, 87);
        assertEquals(1.095, InterviewEvalMetrics.std(scores), 0.001);
    }

    @Test
    @DisplayName("std：哨兵剔除；n<2 或空输入返回 NaN")
    void stdEdge() {
        assertTrue(Double.isNaN(InterviewEvalMetrics.std(Collections.emptyList())));
        assertTrue(Double.isNaN(InterviewEvalMetrics.std(Collections.singletonList(85))));
        List<Integer> withSentinel = Arrays.asList(InterviewEvalJudge.FAILED, 85, 87);
        assertEquals(1.414, InterviewEvalMetrics.std(withSentinel), 0.001);
    }

    @Test
    @DisplayName("maxMinDiff：最大最小差，±3 分口径对应 <=6；哨兵剔除")
    void maxMinDiff() {
        assertEquals(3, InterviewEvalMetrics.maxMinDiff(Arrays.asList(85, 87, 87, 88, 87)));
        assertEquals(5, InterviewEvalMetrics.maxMinDiff(
                Arrays.asList(InterviewEvalJudge.FAILED, 85, 90)));
    }
}
