package com.interviewai.service;

import com.interviewai.common.ScoreProfile;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评分档位注册表 — 把「岗位 × 题型」映射到评分维度。
 * <p>
 * 解析顺序：岗位:题型 → GLOBAL:题型 → null（回落原有三维）。
 * 目前只给场景题建了岗位差异化档位；基础题、项目题仍走原有维度，
 * 后续按同一结构扩展即可，不需要改调用方。
 */
@Component
public class ScoreProfileRegistry {

    private static final Map<String, ScoreProfile> PROFILES = new LinkedHashMap<>();

    static {
        // Java 后端场景题：更看重异常与一致性
        PROFILES.put("JAVA_BACKEND:SCENARIO", new ScoreProfile("JAVA_BACKEND:SCENARIO", 1, List.of(
                new ScoreProfile.Dimension("decomposition", "问题拆解", 35, "是否分层定位问题，排查顺序是否合理"),
                new ScoreProfile.Dimension("tradeoff", "方案取舍", 25, "是否说明方案代价、一致性要求与业务边界"),
                new ScoreProfile.Dimension("exception_handling", "异常处理", 40, "是否覆盖失败、重试、幂等与数据一致性")
        )));

        // Web 前端场景题：更看重状态与时序
        PROFILES.put("WEB_FRONTEND:SCENARIO", new ScoreProfile("WEB_FRONTEND:SCENARIO", 1, List.of(
                new ScoreProfile.Dimension("decomposition", "问题拆解", 30, "是否定位到具体环节，而非泛泛而谈"),
                new ScoreProfile.Dimension("state_timing", "状态与时序", 35, "是否识别竞态、异步顺序与状态同步问题"),
                new ScoreProfile.Dimension("interaction_boundary", "交互与边界", 35, "是否处理加载态、错误态与用户连续操作")
        )));

        // AI 应用开发场景题：更看重依据与失败恢复
        PROFILES.put("AI_APP:SCENARIO", new ScoreProfile("AI_APP:SCENARIO", 1, List.of(
                new ScoreProfile.Dimension("decomposition", "问题拆解", 30, "是否按链路分段定位"),
                new ScoreProfile.Dimension("evidence", "依据与可验证性", 35, "是否给出可量化证据与验证方式"),
                new ScoreProfile.Dimension("failure_recovery", "失败恢复", 35, "是否覆盖超时、降级、重试上限与终止条件")
        )));

        // 岗位未识别但题型是场景题时的兜底
        PROFILES.put("GLOBAL:SCENARIO", new ScoreProfile("GLOBAL:SCENARIO", 1, List.of(
                new ScoreProfile.Dimension("decomposition", "问题拆解", 35, "是否把问题拆成可验证的环节"),
                new ScoreProfile.Dimension("tradeoff", "方案取舍", 35, "是否说明方案代价与适用条件"),
                new ScoreProfile.Dimension("exception_handling", "异常处理", 30, "是否覆盖失败路径与边界情况")
        )));
    }

    /**
     * 按档位标识取回档位。评分时优先用题目上记录的 score_profile，
     * 保证同一场面试内维度口径一致（不随当前配置漂移）。
     */
    public ScoreProfile byCode(String code) {
        return code == null ? null : PROFILES.get(code);
    }

    /**
     * 解析评分档位。返回 null 表示沿用原有三维，调用方不需要分支。
     */
    public ScoreProfile resolve(String positionCode, String questionType) {
        if (questionType == null || questionType.isEmpty()) {
            return null;
        }
        String type = questionType.trim().toUpperCase();
        if (positionCode != null && !positionCode.isEmpty()) {
            ScoreProfile profile = PROFILES.get(positionCode.trim().toUpperCase() + ":" + type);
            if (profile != null) {
                return profile;
            }
        }
        return PROFILES.get("GLOBAL:" + type);
    }
}
