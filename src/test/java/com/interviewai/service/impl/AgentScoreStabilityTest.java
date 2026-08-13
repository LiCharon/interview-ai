package com.interviewai.service.impl;

import cn.hutool.json.JSONObject;
import com.interviewai.utils.InterviewEvalMetrics;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 评分稳定性评测 — 同一 (题目, 回答) 重复评分 N 次，量化 Evaluator 评分一致性
 * <p>
 * 口径（复盘 Q29）：百分制，同一道题同一回答重复评分，取标准差 / 最大最小差，±3 分内算稳定。
 * Prompt 层面已有"保持评分一致性"设计（PromptTemplate.buildEvaluatorSystemPrompt），
 * 本测试量化验证该设计是否达标。
 * <p>
 * 触发：默认 @Disabled；手动开 = 删注解 → {@code mvn test -Dtest=AgentScoreStabilityTest}（需 dev 库 + 真 API），
 * 跑完恢复注解。
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("dev")
@Disabled("离线评测：需 dev 库 + 真实 DeepSeek API。开启 = 删注解 → mvn test -Dtest=AgentScoreStabilityTest，跑完恢复")
@DisplayName("评分稳定性评测（重复评分一致性）")
class AgentScoreStabilityTest {

    @Resource
    private AgentInterviewServiceImpl agentService;

    /** 重复评分次数 */
    private static final int REPS = 5;

    /** 固定样本：同一道题 + 同一份回答（常量保证输入完全一致，不依赖 AI 生成） */
    private static final String QUESTION =
            "请解释 volatile 关键字在 Java 并发中的作用，以及它与 synchronized 的区别。";
    private static final String EXPECTED_POINTS =
            "1. volatile 保证可见性与禁止指令重排（内存屏障）；2. 不保证原子性；3. 与 synchronized 的区别：无锁、适合单写多读场景";
    private static final String USER_ANSWER =
            "volatile 是 Java 的轻量级同步关键字，有两个核心作用：第一，保证可见性——写 volatile 变量会立即刷新到主内存，" +
            "读时从主内存读，避免线程工作内存的过期副本；第二，禁止指令重排序，通过内存屏障实现，保证 happens-before 关系。 " +
            "但它不保证原子性，i++ 这类复合操作仍需 synchronized 或 AtomicInteger。与 synchronized 相比，volatile 无锁、开销更小，" +
            "适合单写多读场景，如状态开关标志位。";
    private static final String QUESTION_TYPE = "TECHNICAL";

    @Test
    @DisplayName("同一回答重复评分 5 次，散布应稳定")
    void scoreStability() {
        List<Integer> scores = new ArrayList<>();
        for (int i = 0; i < REPS; i++) {
            JSONObject result = agentService.runEvaluator(
                    QUESTION, EXPECTED_POINTS, USER_ANSWER, false, QUESTION_TYPE);
            int total = result.getInt("total_score");
            scores.add(total);
            System.out.println("[评分稳定性] 第 " + (i + 1) + " 次: total_score=" + total);
        }

        double std = InterviewEvalMetrics.std(scores);
        int maxMin = InterviewEvalMetrics.maxMinDiff(scores);
        System.out.println("[评分稳定性] 分数=" + scores + ", max-min=" + maxMin + ", 标准差=" + fmt(std));

        // 断言阈值 ±3 口径（max-min <= 6）。实测（2026-08-13，temperature=0.2）：
        // 分数 [85,87,87,88,87]，max-min=3、σ=1.10，远优于 ±3 上限。
        assertTrue(maxMin <= 6,
                "max-min=" + maxMin + " 超出 ±3 口径（<=6），评分一致性劣化");
    }

    private static String fmt(double v) {
        return Double.isNaN(v) ? "NaN" : String.format("%.2f", v);
    }
}
