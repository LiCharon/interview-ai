package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.interviewai.common.AgentState;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AgentChatResponse;
import com.interviewai.dto.response.AgentChatResponse.ChatMessageVO;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AgentInterviewService;
import com.interviewai.service.AiService;
import com.interviewai.utils.DeepSeekClient;
import com.interviewai.utils.PromptTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 模式面试实现 — Subagent 协同架构
 *
 * <pre>
 * 三个独立 Agent，各调一次 chat()，差异化 temperature：
 *   Orchestrator (0.5) → 流程调度，决定下一步动作
 *   Interviewer  (0.7) → 出题 + 追问，需要多样性
 *   Evaluator    (0.2) → 评分，需要一致性和稳定性
 *
 * 对比 Function Calling：
 *   FC = 1 次 chatWithTools()，AI 自主选 tool，所有角色共用 temperature
 *   Subagent = 多次 chat()，Java 代码控制调度，每个角色独立 temperature
 * </pre>
 */
@Slf4j
@Service
public class AgentInterviewServiceImpl implements AgentInterviewService {

    private static final int MAX_FOLLOW_UP_DEPTH = 2;
    private static final int MIN_QUESTIONS_BEFORE_FINISH = 3;
    private static final int MAX_TOTAL_ROUNDS = 8;

    @Resource
    private InterviewRecordMapper recordMapper;

    @Resource
    private InterviewQuestionMapper questionMapper;

    @Resource
    private DeepSeekClient deepSeekClient;

    @Resource
    private AiService aiService;

    // ==================== 公开方法 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentChatResponse startAgentInterview(Long userId, InterviewStartRequest request) {
        // 1. 创建面试记录
        InterviewRecord record = new InterviewRecord();
        record.setUserId(userId);
        record.setPosition(request.getPosition());
        record.setCompany(request.getCompany());
        record.setDifficulty(request.getDifficulty());
        record.setJobType(request.getJobType());
        record.setFocusAreas(request.getFocusAreas() != null
                ? String.join(",", request.getFocusAreas()) : null);
        record.setJdContent(request.getJdContent());
        record.setResumeContent(request.getResumeContent());
        record.setQuestionCount(0);
        record.setMode("AGENT");
        record.setStatus("IN_PROGRESS");
        record.setAgentState(AgentState.AWAITING_DECISION.name());
        record.setStartedAt(LocalDateTime.now());
        recordMapper.insert(record);
        log.info("Subagent 面试创建: recordId={}, state={}", record.getId(), record.getAgentState());

        // 2. Orchestrator 决策 → 必然是 ASK_QUESTION
        JSONObject decision = runOrchestrator(0, 0, null, "START");
        log.info("Orchestrator 决策: action={}, reason={}",
                decision.getStr("action"), decision.getStr("reason"));

        // 3. Interviewer 出第一题
        transitionState(record, AgentState.AWAITING_DECISION, AgentState.EVALUATING);
        List<Map<String, Object>> chatHistory = new ArrayList<>();
        JSONObject questionResult = runInterviewer(record, "SAME", "", null, null, null, 0);
        InterviewQuestion q = saveQuestion(record.getId(), questionResult,
                record.getQuestionCount() + 1);
        transitionState(record, AgentState.EVALUATING, AgentState.AWAITING_ANSWER);

        // 4. 构建对话历史 + 响应
        record.setQuestionCount(record.getQuestionCount() + 1);
        recordMapper.updateById(record);

        String assistantContent = buildQuestionDisplay(q);
        saveChatMessage(chatHistory, "assistant", assistantContent);
        record.setConversationHistory(JSONUtil.toJsonStr(chatHistory));
        recordMapper.updateById(record);

        List<ChatMessageVO> messages = new ArrayList<>();
        messages.add(buildQuestionVO(q));

        return new AgentChatResponse(record.getId(), messages, record.getStatus(), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentChatResponse agentChat(Long userId, Long recordId, String userMessage) {
        // 1. 校验
        InterviewRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new BusinessException(ResultCode.INTERVIEW_NOT_FOUND);
        if (!record.getUserId().equals(userId))
            throw new BusinessException(ResultCode.INTERVIEW_NOT_BELONG);
        if ("COMPLETED".equals(record.getStatus()))
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
        if (!"AGENT".equals(record.getMode()))
            throw new BusinessException(ResultCode.BAD_REQUEST, "该面试不是Agent模式");

        // 1.5 状态机校验 —— 只有 AWAITING_ANSWER 状态才能提交回答
        String currentState = record.getAgentState();
        if (currentState != null && !AgentState.AWAITING_ANSWER.name().equals(currentState)) {
            log.warn("非法状态提交回答: recordId={}, state={}", recordId, currentState);
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "当前状态不允许提交回答，请等待 AI 出题");
        }

        // 1.6 __resume__ — 恢复会话，返回当前题目不调 LLM
        if ("__resume__".equals(userMessage)) {
            return buildResumeResponse(record, recordId);
        }

        // 2. 状态切换: AWAITING_ANSWER → EVALUATING
        transitionState(record, AgentState.AWAITING_ANSWER, AgentState.EVALUATING);

        // 3. 加载对话历史并追加用户消息
        List<Map<String, Object>> chatHistory = loadChatHistory(record.getConversationHistory());
        saveChatMessage(chatHistory, "user", userMessage);

        // 3. 找到当前题目，存储用户回答
        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));

        InterviewQuestion currentQ = findCurrentQuestion(questions);
        if (currentQ == null) {
            log.warn("找不到当前题目，创建新题占位");
            currentQ = new InterviewQuestion();
            currentQ.setRecordId(recordId);
            currentQ.setQuestion("(系统占位)");
            currentQ.setQuestionType("TECH_BASIC");
            currentQ.setExpectedPoints("[]");
            currentQ.setQuestionOrder(questions.size() + 1);
            currentQ.setUserAnswer(userMessage);
            questionMapper.insert(currentQ);
        } else if (currentQ.getFollowUpQuestion() != null
                && currentQ.getFollowUpAnswer() == null) {
            currentQ.setFollowUpAnswer(userMessage);
            questionMapper.updateById(currentQ);
        } else {
            currentQ.setUserAnswer(userMessage);
            questionMapper.updateById(currentQ);
        }

        // 4. 计算当前状态
        int questionCount = questions.size();
        int followUpDepth = countFollowUpDepth(currentQ);

        // 5. Orchestrator 决策 → 必然是 EVALUATE
        JSONObject decision = runOrchestrator(questionCount, followUpDepth, null, "USER_ANSWERED");
        log.info("Orchestrator 决策: {}", decision.getStr("action"));

        // 6. Evaluator 评分
        boolean isFollowUp = currentQ.getFollowUpQuestion() != null
                && currentQ.getFollowUpAnswer() != null;
        String answer = isFollowUp ? currentQ.getFollowUpAnswer() : currentQ.getUserAnswer();
        String questionText = isFollowUp ? currentQ.getFollowUpQuestion() : currentQ.getQuestion();
        JSONObject scoreResult = runEvaluator(questionText,
                currentQ.getExpectedPoints(), answer, isFollowUp);

        // 7. 更新题目评分
        BigDecimal totalScore = new BigDecimal(scoreResult.getInt("total_score"));
        if (isFollowUp) {
            currentQ.setFollowUpScore(totalScore);
            currentQ.setFollowUpFeedback(scoreResult.getStr("feedback"));
            currentQ.setFollowUpAnsweredAt(LocalDateTime.now());
        } else {
            currentQ.setScore(totalScore);
            currentQ.setScoreBreakdown(JSONUtil.toJsonStr(scoreResult));
            currentQ.setFeedback(scoreResult.getStr("feedback"));
            currentQ.setSupplement(scoreResult.getStr("supplement"));
            currentQ.setAnsweredAt(LocalDateTime.now());
        }
        questionMapper.updateById(currentQ);

        List<ChatMessageVO> responseMessages = new ArrayList<>();
        responseMessages.add(buildScoreVO(currentQ, scoreResult, isFollowUp));
        saveChatMessage(chatHistory, "assistant",
                buildScoreDisplay(currentQ, scoreResult, isFollowUp));

        // 7.5 评分完成 → AWAITING_DECISION
        transitionState(record, AgentState.EVALUATING, AgentState.AWAITING_DECISION);

        // 8. Orchestrator 再决策 → NEXT_QUESTION / FOLLOW_UP / FINISH
        decision = runOrchestrator(questionCount, followUpDepth,
                totalScore.intValue(), "EVALUATED");
        String action = decision.getStr("action");
        log.info("Orchestrator 评分后决策: action={}, reason={}", action, decision.getStr("reason"));

        // 9. 执行决策
        transitionState(record, AgentState.AWAITING_DECISION, AgentState.EVALUATING);
        switch (action) {
            case "FOLLOW_UP": {
                if (followUpDepth >= MAX_FOLLOW_UP_DEPTH) {
                    log.warn("Orchestrator 返回 FOLLOW_UP 但已达上限，强制 NEXT_QUESTION");
                    action = "NEXT_QUESTION";
                    // fall through to NEXT_QUESTION
                } else {
                    JSONObject followUpResult = runInterviewer(record, "SAME", "",
                            currentQ.getQuestion(), answer,
                            scoreResult.getStr("feedback"), followUpDepth + 1);
                    currentQ.setFollowUpQuestion(followUpResult.getStr("question"));
                    questionMapper.updateById(currentQ);

                    ChatMessageVO fuVO = buildFollowUpVO(currentQ, followUpResult.getStr("question"));
                    responseMessages.add(fuVO);
                    saveChatMessage(chatHistory, "assistant",
                            "🔍 追问：" + followUpResult.getStr("question"));
                    transitionState(record, AgentState.EVALUATING, AgentState.AWAITING_ANSWER);
                    break;
                }
            }
            case "NEXT_QUESTION": {
                if (questionCount >= MAX_TOTAL_ROUNDS) {
                    log.info("已达最大轮次限制，强制结束");
                    action = "FINISH";
                    // fall through to FINISH
                } else {
                    JSONObject newQ = runInterviewer(record,
                            scoreToDifficultyHint(totalScore.intValue()),
                            buildPreviousQuestionsSummary(questions),
                            null, null, null, 0);
                    InterviewQuestion nq = saveQuestion(recordId, newQ, questionCount + 1);
                    record.setQuestionCount(questionCount + 1);

                    ChatMessageVO qVO = buildQuestionVO(nq);
                    responseMessages.add(qVO);
                    saveChatMessage(chatHistory, "assistant", buildQuestionDisplay(nq));
                    transitionState(record, AgentState.EVALUATING, AgentState.AWAITING_ANSWER);
                    break;
                }
            }
            case "FINISH": {
                // fall through to finish
            }
            default: {
                if (!"FINISH".equals(action) && !"NEXT_QUESTION".equals(action)
                        && !"FOLLOW_UP".equals(action)) {
                    log.warn("Orchestrator 返回未知动作: {}，默认结束", action);
                }
                ChatMessageVO finishVO = executeFinish(record, questions);
                responseMessages.add(finishVO);
                saveChatMessage(chatHistory, "assistant",
                        "面试结束。综合评分：" + record.getTotalScore() + "分");
            }
        }

        // 10. 持久化
        record.setConversationHistory(JSONUtil.toJsonStr(chatHistory));
        recordMapper.updateById(record);

        return new AgentChatResponse(recordId, responseMessages, record.getStatus(),
                record.getTotalScore());
    }

    // ==================== 三个 Agent 方法 ====================

    /**
     * Orchestrator Agent — 流程调度 (temperature 0.5)
     */
    private JSONObject runOrchestrator(int questionCount, int followUpDepth,
                                        Integer lastScore, String lastAction) {
        String systemPrompt = PromptTemplate.buildOrchestratorSystemPrompt();
        String userPrompt = PromptTemplate.buildOrchestratorUserPrompt(
                questionCount, followUpDepth, lastScore, lastAction);
        String raw = deepSeekClient.chat(systemPrompt, userPrompt, 0.5);
        return parseAgentJson(raw, "Orchestrator");
    }

    /**
     * Interviewer Agent — 出题 (temperature 0.7)
     * <p>
     * 两种模式：
     * - 普通出题：followUpOriginalQuestion 为 null
     * - 追问出题：followUpOriginalQuestion 非 null
     */
    private JSONObject runInterviewer(InterviewRecord record, String difficultyHint,
                                       String previousSummary,
                                       String followUpOriginalQuestion,
                                       String followUpUserAnswer,
                                       String evaluatorFeedback, int followUpDepth) {
        String systemPrompt = PromptTemplate.buildInterviewerSystemPrompt(
                record.getPosition(), record.getCompany(),
                record.getDifficulty(), record.getResumeContent());

        String userPrompt;
        if (followUpOriginalQuestion != null) {
            userPrompt = PromptTemplate.buildInterviewerFollowUpPrompt(
                    followUpOriginalQuestion, followUpUserAnswer,
                    evaluatorFeedback, followUpDepth);
        } else {
            userPrompt = PromptTemplate.buildInterviewerQuestionPrompt(
                    record.getQuestionCount() + 1, difficultyHint, previousSummary);
        }

        String raw = deepSeekClient.chat(systemPrompt, userPrompt, 0.7);
        return parseAgentJson(raw, "Interviewer");
    }

    /**
     * Evaluator Agent — 评分 (temperature 0.2)
     */
    private JSONObject runEvaluator(String question, String expectedPoints,
                                     String userAnswer, boolean isFollowUp) {
        String systemPrompt = PromptTemplate.buildEvaluatorSystemPrompt();
        String userPrompt = PromptTemplate.buildEvaluatorUserPrompt(
                question, expectedPoints, userAnswer, isFollowUp);
        String raw = deepSeekClient.chat(systemPrompt, userPrompt, 0.2);
        return parseAgentJson(raw, "Evaluator");
    }

    // ==================== 辅助方法 ====================

    /** 通用 JSON 解析 —— 含 markdown 清理和异常包装 */
    private JSONObject parseAgentJson(String raw, String agentName) {
        String cleaned = DeepSeekClient.cleanJson(raw);
        try {
            JSONObject obj = JSONUtil.parseObj(cleaned);
            if (obj.isEmpty()) {
                throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                        agentName + " 返回为空");
            }
            return obj;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} 返回格式异常: raw={}", agentName, raw);
            throw new BusinessException(ResultCode.AI_RESPONSE_FORMAT_ERROR,
                    agentName + " 返回格式异常，请稍后重试");
        }
    }

    /** 存储题目并返回实体 */
    private InterviewQuestion saveQuestion(Long recordId, JSONObject result, int order) {
        InterviewQuestion q = new InterviewQuestion();
        q.setRecordId(recordId);
        q.setQuestion(result.getStr("question"));
        q.setQuestionType(result.getStr("question_type"));
        q.setExpectedPoints(JSONUtil.toJsonStr(result.getJSONArray("expected_points")));
        q.setQuestionOrder(order);
        questionMapper.insert(q);
        return q;
    }

    /** 找到当前正在进行的题目 */
    private InterviewQuestion findCurrentQuestion(List<InterviewQuestion> questions) {
        if (questions.isEmpty()) return null;
        // 倒序找：优先返回有追问未答的，其次返回主回答未答的
        for (int i = questions.size() - 1; i >= 0; i--) {
            InterviewQuestion q = questions.get(i);
            if (q.getFollowUpQuestion() != null && q.getFollowUpAnswer() == null) return q;
        }
        for (int i = questions.size() - 1; i >= 0; i--) {
            InterviewQuestion q = questions.get(i);
            if (q.getUserAnswer() == null) return q;
        }
        // 所有题都答了，返回最后一题
        return questions.get(questions.size() - 1);
    }

    /** 计算当前题目的追问深度 */
    private int countFollowUpDepth(InterviewQuestion q) {
        if (q.getFollowUpQuestion() == null) return 0;
        if (q.getFollowUpAnswer() == null) return 1; // 追问已出但还没答
        return q.getFollowUpScore() != null ? 1 : 1; // 追问已答（可能已评分或未评分）
    }

    /** 分数 → 难度建议 */
    private String scoreToDifficultyHint(int score) {
        if (score >= 85) return "HARDER";
        if (score < 60) return "EASIER";
        return "SAME";
    }

    /** 构建已出题目摘要（避免重复） */
    private String buildPreviousQuestionsSummary(List<InterviewQuestion> questions) {
        if (questions.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (InterviewQuestion q : questions) {
            sb.append("- [").append(q.getQuestionType()).append("] ")
                    .append(q.getQuestion());
            if (q.getQuestion().length() > 30) {
                sb.setLength(sb.length() - q.getQuestion().length() + 30);
                sb.append("...");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    /** 保存消息到对话历史 */
    private void saveChatMessage(List<Map<String, Object>> history,
                                  String role, String content) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("role", role);
        msg.put("content", content);
        msg.put("time", System.currentTimeMillis());
        history.add(msg);
    }

    /** 加载对话历史 */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> loadChatHistory(String json) {
        if (json == null || json.isEmpty()) return new ArrayList<>();
        try {
            return (List<Map<String, Object>>) (List<?>) JSONUtil.parseArray(json).toList(Map.class);
        } catch (Exception e) {
            log.warn("加载对话历史失败", e);
            return new ArrayList<>();
        }
    }

    // ==================== 结束面试 ====================

    private ChatMessageVO executeFinish(InterviewRecord record,
                                         List<InterviewQuestion> questions) {
        // 计算平均分
        BigDecimal totalScore = BigDecimal.ZERO;
        int answeredCount = 0;
        for (InterviewQuestion q : questions) {
            if (q.getScore() != null) {
                totalScore = totalScore.add(q.getScore());
                answeredCount++;
            }
        }
        BigDecimal avgScore = answeredCount > 0
                ? totalScore.divide(new BigDecimal(answeredCount), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 反思：汇总薄弱知识点（调用已有的 analyzeWeakTopics）
        try {
            String questionsJson = buildReportQuestionsJson(questions);
            JSONArray weakTopics = aiService.analyzeWeakTopics(questionsJson);
            record.setWeakTopicsJson(JSONUtil.toJsonStr(weakTopics));
            log.info("薄弱点分析完成: recordId={}, topics={}", record.getId(), weakTopics.size());
        } catch (Exception e) {
            log.warn("薄弱点分析失败，跳过: recordId={}", record.getId(), e);
        }

        // 生成报告
        String report;
        try {
            report = aiService.generateReport(record.getPosition(), record.getCompany(),
                    record.getDifficulty(), record.getJobType(),
                    buildReportQuestionsJson(questions));
        } catch (Exception e) {
            log.error("报告生成失败", e);
            report = "面试结束。平均分：" + avgScore;
        }

        record.setReport(report);
        record.setTotalScore(avgScore);
        record.setStatus("COMPLETED");
        record.setAgentState(AgentState.COMPLETED.name());
        record.setFinishedAt(LocalDateTime.now());
        recordMapper.updateById(record);

        log.info("Subagent 面试结束: recordId={}, avgScore={}, state=COMPLETED",
                record.getId(), avgScore);

        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("finish_interview");
        vo.setContent("面试结束，综合评分：" + avgScore + "分");
        vo.setScore(avgScore);
        return vo;
    }

    private String buildReportQuestionsJson(List<InterviewQuestion> questions) {
        cn.hutool.json.JSONArray arr = new cn.hutool.json.JSONArray();
        for (InterviewQuestion q : questions) {
            JSONObject item = new JSONObject();
            item.set("question", q.getQuestion());
            item.set("type", q.getQuestionType());
            item.set("answer", q.getUserAnswer() != null ? q.getUserAnswer() : "未作答");
            item.set("score", q.getScore());
            item.set("feedback", q.getFeedback());
            if (q.getFollowUpQuestion() != null) {
                JSONObject fu = new JSONObject();
                fu.set("question", q.getFollowUpQuestion());
                fu.set("answer", q.getFollowUpAnswer());
                fu.set("score", q.getFollowUpScore());
                fu.set("feedback", q.getFollowUpFeedback());
                item.set("followUp", fu);
            }
            arr.add(item);
        }
        return arr.toString();
    }

    // ==================== 状态机 + 恢复 + 中止 ====================

    /**
     * 状态跳转 —— 白名单校验 + 立即持久化。
     * 非法跳转直接抛异常，不依赖 LLM 判断。
     */
    private void transitionState(InterviewRecord record, AgentState from, AgentState to) {
        String currentStateStr = record.getAgentState();
        AgentState currentState = currentStateStr != null
                ? AgentState.valueOf(currentStateStr) : null;

        if (currentState != null && !currentState.canTransitionTo(to)) {
            log.error("非法状态跳转: recordId={}, {} → {} (expected from {})",
                    record.getId(), currentState, to, from);
            throw new BusinessException(ResultCode.INTERNAL_ERROR,
                    "面试状态异常，请刷新页面重试");
        }
        record.setAgentState(to.name());
        recordMapper.updateById(record);
        log.debug("状态跳转: recordId={}, {} → {}", record.getId(), from, to);
    }

    /**
     * __resume__ 恢复 —— 不调 LLM，直接返回当前题目让用户继续
     */
    private AgentChatResponse buildResumeResponse(InterviewRecord record, Long recordId) {
        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));
        InterviewQuestion currentQ = findCurrentQuestion(questions);

        List<ChatMessageVO> messages = new ArrayList<>();
        if (currentQ != null) {
            if (currentQ.getFollowUpQuestion() != null && currentQ.getFollowUpAnswer() == null) {
                messages.add(buildFollowUpVO(currentQ, currentQ.getFollowUpQuestion()));
            } else if (currentQ.getUserAnswer() == null) {
                messages.add(buildQuestionVO(currentQ));
            }
        }
        log.info("resume 恢复会话: recordId={}, state={}", recordId, record.getAgentState());
        return new AgentChatResponse(recordId, messages, record.getStatus(), record.getTotalScore());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentChatResponse abortAgentInterview(Long userId, Long recordId) {
        InterviewRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new BusinessException(ResultCode.INTERVIEW_NOT_FOUND);
        if (!record.getUserId().equals(userId))
            throw new BusinessException(ResultCode.INTERVIEW_NOT_BELONG);
        if ("COMPLETED".equals(record.getStatus()))
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);

        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId));

        // 计算已有平均分（已评分的题目）
        BigDecimal totalScore = BigDecimal.ZERO;
        int answeredCount = 0;
        for (InterviewQuestion q : questions) {
            if (q.getScore() != null) {
                totalScore = totalScore.add(q.getScore());
                answeredCount++;
            }
        }
        BigDecimal avgScore = answeredCount > 0
                ? totalScore.divide(new BigDecimal(answeredCount), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        record.setTotalScore(avgScore);
        record.setStatus("COMPLETED");
        record.setAgentState(AgentState.COMPLETED.name());
        record.setFinishedAt(LocalDateTime.now());
        record.setReport("面试已提前结束。完成了 " + answeredCount + " 题，平均分：" + avgScore);
        recordMapper.updateById(record);

        log.info("Agent 面试中止: recordId={}, answeredCount={}, avgScore={}",
                recordId, answeredCount, avgScore);

        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("finish_interview");
        vo.setContent("面试已提前结束。完成了 " + answeredCount + " 题，平均分：" + avgScore + "分");
        vo.setScore(avgScore);
        return new AgentChatResponse(recordId, List.of(vo), "COMPLETED", avgScore);
    }

    // ==================== ChatMessageVO 构建方法 ====================

    private ChatMessageVO buildQuestionVO(InterviewQuestion q) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("ask_question");
        vo.setQuestionId(q.getId());
        vo.setQuestion(q.getQuestion());
        vo.setQuestionType(q.getQuestionType());
        return vo;
    }

    private ChatMessageVO buildScoreVO(InterviewQuestion q, JSONObject score,
                                        boolean isFollowUp) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("evaluate_answer");
        vo.setQuestionId(q.getId());
        vo.setScore(new BigDecimal(score.getInt("total_score")));
        vo.setCorrectness(score.getInt("correctness"));
        vo.setDepth(score.getInt("depth"));
        vo.setExpression(score.getInt("expression"));
        vo.setFeedback(score.getStr("feedback"));
        if (!isFollowUp) {
            vo.setSupplement(score.getStr("supplement"));
        }
        return vo;
    }

    private ChatMessageVO buildFollowUpVO(InterviewQuestion q, String followUpText) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("ask_question");
        vo.setQuestionId(q.getId());
        vo.setQuestion(followUpText);
        vo.setQuestionType(q.getQuestionType());
        return vo;
    }

    private String buildQuestionDisplay(InterviewQuestion q) {
        return "📝 第" + q.getQuestionOrder() + "题 [" + q.getQuestionType() + "]："
                + q.getQuestion();
    }

    private String buildScoreDisplay(InterviewQuestion q, JSONObject score,
                                      boolean isFollowUp) {
        return (isFollowUp ? "📊 追问评分：" : "📊 评分：")
                + score.getInt("total_score") + "分 | "
                + "正确性" + score.getInt("correctness")
                + " 深度" + score.getInt("depth")
                + " 表达" + score.getInt("expression")
                + "\n" + score.getStr("feedback");
    }
}
