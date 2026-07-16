package com.interviewai.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.utils.DeepSeekClient;
import com.interviewai.utils.PromptTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * AI 服务 — 封装所有与 DeepSeek 的交互逻辑
 *
 * 职责：构建 Prompt → 调 DeepSeekClient → 解析 JSON 响应 → 返回结构化数据
 */
@Slf4j
@Service
public class AiService {

    @Resource
    private DeepSeekClient deepSeekClient;

    /**
     * 根据 JD + 简历 + 配置，让 AI 生成个性化面试题
     *
     * @return JSONArray — AI 返回的题目列表（每道题含 question/type/expectedPoints）
     */
    public JSONArray generateQuestions(String position, String company,
                                       String difficulty, String jobType,
                                       int questionCount, List<String> focusAreas,
                                       String jdContent, String resumeContent) {
        // 第1步：组装 Prompt
        String systemPrompt = PromptTemplate.buildQuestionSystemPrompt();
        String userPrompt = PromptTemplate.buildQuestionUserPrompt(
                position, company, difficulty, jobType,
                questionCount, focusAreas, jdContent, resumeContent);

        // 第2步：调 DeepSeek API
        String aiResponse = deepSeekClient.chat(systemPrompt, userPrompt, 0.7);

        // 第3步：清理并解析 JSON
        String jsonStr = DeepSeekClient.cleanJson(aiResponse);
        JSONArray questions;

        try {
            questions = JSONUtil.parseArray(jsonStr);
        } catch (Exception e) {
            log.error("AI 出题返回格式异常: {}", jsonStr);
            throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                    "AI 出题返回格式异常，请稍后重试");
        }

        // 第4步：校验题目数量
        if (questions == null || questions.size() == 0) {
            throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                    "AI 未生成题目，请检查 JD 和简历内容是否完整");
        }

        // 第5步：逐题校验必填字段，防止 AI 返回半截对象导致下游 NPE
        for (int i = 0; i < questions.size(); i++) {
            JSONObject q = questions.getJSONObject(i);
            if (q == null) {
                log.error("AI 返回题目数组含 null 元素: index={}", i);
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                        "AI 出题返回格式异常，请稍后重试");
            }
            String question = q.getStr("question");
            String type = q.getStr("type");
            Object expectedPoints = q.get("expectedPoints");
            if (question == null || question.trim().isEmpty()
                    || type == null || type.trim().isEmpty()
                    || !(expectedPoints instanceof JSONArray) || ((JSONArray) expectedPoints).isEmpty()) {
                log.error("AI 返回题目缺少必填字段: question={}, type={}, expectedPoints={}",
                        question, type, expectedPoints);
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                        "AI 出题返回格式异常，请稍后重试");
            }
        }

        log.info("AI 出题成功: 生成{}道题", questions.size());
        return questions;
    }

    /**
     * 对用户的回答进行评分
     *
     * @param question       题目内容
     * @param expectedPoints 期望得分点（JSON字符串）
     * @param userAnswer     用户回答
     * @return JSONObject — 评分结果（totalScore/correctness/depth/expression/feedback/supplement/followUpQuestion）
     */
    public JSONObject scoreAnswer(String question, String expectedPoints, String userAnswer) {
        String systemPrompt = PromptTemplate.buildScoreSystemPrompt();
        String userPrompt = PromptTemplate.buildScoreUserPrompt(question, expectedPoints, userAnswer);

        String aiResponse = deepSeekClient.chat(systemPrompt, userPrompt, 0.3);
        String jsonStr = DeepSeekClient.cleanJson(aiResponse);

        JSONObject result;
        try {
            result = JSONUtil.parseObj(jsonStr);
        } catch (Exception e) {
            log.error("AI 评分返回格式异常: {}", jsonStr);
            throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                    "AI 评分返回格式异常，请稍后重试");
        }

        // 校验评分在有效范围内，防止 AI 返回异常值（如 9999）污染面试报告
        Integer totalScore = result.getInt("totalScore");
        if (totalScore == null || totalScore < 0 || totalScore > 100) {
            log.error("AI 评分超出有效范围: totalScore={}", totalScore);
            throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                    "AI 评分结果异常，请稍后重试");
        }

        return result;
    }

    /**
     * 生成面试报告
     *
     * @param position      面试岗位
     * @param company       目标公司
     * @param difficulty    难度
     * @param jobType       实习类型
     * @param questionsJson 题目与回答详情（JSON字符串）
     * @return Markdown 格式的面试报告
     */
    public String generateReport(String position, String company,
                                  String difficulty, String jobType,
                                  String questionsJson) {
        String systemPrompt = PromptTemplate.buildReportSystemPrompt();
        String userPrompt = PromptTemplate.buildReportUserPrompt(
                position, company, difficulty, jobType, questionsJson);

        return deepSeekClient.chat(systemPrompt, userPrompt, 0.5);
    }

    /**
     * 根据关键词搜索面经并总结
     *
     * @param keyword         搜索关键词
     * @param experiencesJson 检索到的面经列表（JSON字符串）
     * @return AI 总结（Markdown格式）
     */
    public String searchExperiences(String keyword, String experiencesJson) {
        String systemPrompt = PromptTemplate.buildExperienceSearchSystemPrompt();
        String userPrompt = PromptTemplate.buildExperienceSearchUserPrompt(keyword, experiencesJson);

        return deepSeekClient.chat(systemPrompt, userPrompt, 0.5);
    }

    /**
     * AI 模拟生成岗位 JD
     *
     * @param company  公司名
     * @param position 岗位
     * @param jobType  实习类型
     * @return Markdown 格式的模拟 JD
     */
    public String generateJd(String company, String position, String jobType) {
        String userPrompt = PromptTemplate.buildJdSearchPrompt(company, position, jobType);
        return deepSeekClient.chat("你是一个专业的HR，擅长撰写岗位描述。", userPrompt, 0.7);
    }
}
