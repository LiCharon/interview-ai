package com.interviewai.utils;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 评测 Judge — LLM-as-judge 打分器，离线评测闭环（①）用
 * <p>
 * 非 Spring Bean（RagasMetrics 先例）。所有打分容错：失败返回 {@link #FAILED} 哨兵，
 * 由聚合层（InterviewEvalMetrics）剔除，单条失败不拖垮整体。
 */
@Slf4j
public class InterviewEvalJudge {

    /** 失败哨兵值：聚合统计时剔除 */
    public static final int FAILED = -1;

    private final DeepSeekClient llm;

    public InterviewEvalJudge(DeepSeekClient llm) {
        this.llm = llm;
    }

    /**
     * 追问相关性评分 0-100：针对性(60) + 追问价值(40)。
     *
     * @param suggestion 评分官建议的追问方向（DB 未落库时为 null）
     * @return 0-100；失败返回 {@link #FAILED}
     */
    public int scoreFollowUpRelevance(String originalQuestion, String userAnswer,
                                      String evaluatorFeedback, String suggestion,
                                      String followUpQuestion) {
        try {
            String raw = llm.chat(
                    PromptTemplate.buildFollowUpRelevanceJudgeSystemPrompt(),
                    PromptTemplate.buildFollowUpRelevanceJudgeUserPrompt(
                            originalQuestion, userAnswer, evaluatorFeedback, suggestion, followUpQuestion),
                    0.1);
            String cleaned = DeepSeekClient.cleanJson(raw);
            JSONObject obj = JSONUtil.parseObj(cleaned);
            int score = obj.getInt("score", FAILED);
            return score >= 0 && score <= 100 ? score : FAILED;
        } catch (Exception e) {
            log.warn("追问相关性评分失败: {}", e.getMessage());
            return FAILED;
        }
    }

    /**
     * JD 匹配度批量评分 — 一次 LLM 调用处理全部主问题。
     *
     * @return idx → 0-100；整批失败返回空 Map
     */
    public Map<Integer, Integer> scoreJdMatchBatch(String jdContent, String position, List<String> questions) {
        Map<Integer, Integer> result = new LinkedHashMap<>();
        if (questions == null || questions.isEmpty()) return result;
        try {
            String raw = llm.chat(
                    PromptTemplate.buildJdMatchJudgeSystemPrompt(),
                    PromptTemplate.buildJdMatchJudgeUserPrompt(jdContent, position, questions),
                    0.1);
            String cleaned = DeepSeekClient.cleanJson(raw);
            JSONArray arr = JSONUtil.parseArray(cleaned);
            for (int i = 0; i < arr.size(); i++) {
                JSONObject o = arr.getJSONObject(i);
                int idx = o.getInt("idx", i);
                int score = o.getInt("score", FAILED);
                result.put(idx, (score >= 0 && score <= 100) ? score : FAILED);
            }
        } catch (Exception e) {
            log.warn("JD 匹配度批量评分失败: {}", e.getMessage());
            return new LinkedHashMap<>();
        }
        return result;
    }
}
