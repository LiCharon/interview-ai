package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.interviewai.common.AgentState;
import com.interviewai.common.BusinessException;
import com.interviewai.common.JdSource;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AgentChatResponse;
import com.interviewai.dto.response.AgentChatResponse.ChatMessageVO;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.entity.JobPosition;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AgentInterviewService;
import com.interviewai.service.AiService;
import com.interviewai.service.CatalogService;
import com.interviewai.utils.DeepSeekClient;
import com.interviewai.utils.PromptTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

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
    /** SSE 空闲超时：一轮最多 3 次 LLM 调用 × 单次最多 60s = 180s，须留足余量（包级可见供测试断言） */
    static final long SSE_TIMEOUT_MS = 300_000L;
    /** 心跳间隔：LLM 调用期间无 SSE 输出，每 30s 发 comment 事件保活防断流 */
    private static final long HEARTBEAT_INTERVAL_MS = 30_000L;

    @Resource
    private InterviewRecordMapper recordMapper;

    @Resource
    private InterviewQuestionMapper questionMapper;

    @Resource
    private DeepSeekClient deepSeekClient;

    @Resource
    private AiService aiService;

    @Resource
    private CatalogService catalogService;

    /** 编程式事务：只包"数据库写"阶段（毫秒级），AI 调用在事务外，避免长占连接池 */
    @Resource
    private TransactionTemplate transactionTemplate;

    // ==================== 公开方法 ====================

    @Override
    public AgentChatResponse startAgentInterview(Long userId, InterviewStartRequest request) {
        // 1. 内存构建面试记录（先不落库：AI 失败不产生任何残留记录）
        InterviewRecord record = new InterviewRecord();
        record.setUserId(userId);
        record.setPosition(request.getPosition());
        if (request.getPositionCode() != null && !request.getPositionCode().isBlank()) {
            JobPosition position = catalogService.requireEnabledPosition(request.getPositionCode());
            String jd = request.getJdContent();
            boolean generated = jd != null && jd.contains(JdSource.MARK);
            if (jd == null || jd.isBlank() || (generated && !Boolean.TRUE.equals(request.getJdConfirmed()))) {
                throw new BusinessException(ResultCode.GENERATED_JD_NOT_CONFIRMED,
                        "请提供真实 JD，或确认训练用 JD 后再开始面试");
            }
            record.setPosition(position.getName());
            record.setPositionCode(position.getCode());
            record.setJdSource(generated ? JdSource.GENERATED : JdSource.REAL);
        }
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

        // 2. Interviewer 出第一题（事务外：AI 最长 60s，不占数据库连接）
        // 面试刚开始，无需 Orchestrator 决策，直接出题；
        // 状态机白名单：AWAITING_DECISION 不允许回 EVALUATING，出题期间保持 AWAITING_DECISION，出完再转等待
        List<Map<String, Object>> chatHistory = new ArrayList<>();
        JSONObject questionResult = runInterviewer(record, "SAME", "", null, null, null, null, 0);

        // 3. 事务内落库：建记录 + 存题 + 状态推进 + 对话历史（毫秒级，要么全成要么全没）
        return transactionTemplate.execute(status -> {
            recordMapper.insert(record);
            log.info("Subagent 面试创建: recordId={}, state={}", record.getId(), record.getAgentState());

            InterviewQuestion q = saveQuestion(record.getId(), questionResult,
                    record.getQuestionCount() + 1);
            transitionState(record, AgentState.AWAITING_DECISION, AgentState.AWAITING_ANSWER);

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
        });
    }

    @Override
    public AgentChatResponse agentChat(Long userId, Long recordId, String userMessage) {
        // 1. 校验
        InterviewRecord record = validateAgentChat(userId, recordId, userMessage);

        // 1.6 __resume__ — 恢复会话，返回当前题目不调 LLM（顺带修复僵尸状态）
        if ("__resume__".equals(userMessage)) {
            recoverZombieState(recordId);
            return buildResumeResponse(record, recordId);
        }

        // 2-10. 执行一轮 Agent 对话（评分→决策→出题/追问/结束），消息收集到 List
        try {
            List<ChatMessageVO> messages = new ArrayList<>();
            runAgentTurn(record, recordId, userMessage, messages::add);

            return new AgentChatResponse(recordId, messages, record.getStatus(),
                    record.getAvgScore());
        } catch (Exception e) {
            // 同步版已去整体事务（C 批），中途失败会留下已落库的中间状态 → 自动恢复为可回答
            // 与 SSE 版一致；CAS 条件更新，已结束/已回退的状态不会被误改
            recoverZombieState(recordId);
            throw e;
        }
    }

    /**
     * 执行一轮 Agent 对话：评分 → Orchestrator 决策 → 出题/追问/结束。
     * 每产生一条展示消息立即通过 sink 推送（同步版收集到 List，SSE 版逐个发送）。
     * <p>
     * 注意：每一步 DB 操作即时落库（updateById 立即持久化，事务不跨 AI 调用），
     * 中途失败由调用方 recoverZombieState 恢复为可回答状态（C 批后同步版与 SSE 版一致）。
     */
    private void runAgentTurn(InterviewRecord record, Long recordId, String userMessage,
                              Consumer<ChatMessageVO> messageSink) {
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
        } else {
            String pendingFollowUp = getCurrentFollowUpQuestion(currentQ);
            if (pendingFollowUp != null) {
                // 追问回答：写入追问链对应层（第 1 层镜像旧列，兼容 pipeline 与旧数据）
                List<JSONObject> followUps = loadFollowUps(currentQ);
                if (followUps.isEmpty()) {
                    // 旧数据：第 1 层追问只存旧列
                    currentQ.setFollowUpAnswer(userMessage);
                } else {
                    JSONObject fu = followUps.get(followUps.size() - 1);
                    fu.set("answer", userMessage);
                    saveFollowUps(currentQ, followUps);
                    if (followUps.size() == 1) {
                        currentQ.setFollowUpAnswer(userMessage);
                    }
                }
            } else {
                currentQ.setUserAnswer(userMessage);
            }
            questionMapper.updateById(currentQ);
        }

        // 4. 计算当前状态
        int questionCount = questions.size();
        int followUpDepth = countFollowUpDepth(currentQ);

        // 5. Evaluator 评分（用户已回答，直接评分，无需 Orchestrator 决策）
        // 判定本次回答落在追问链哪一层：链上最后一项已答 → 该层；否则第 1 层旧列镜像已答 → 第 1 层；否则主回答
        List<JSONObject> followUps = loadFollowUps(currentQ);
        int followUpIndex = -1; // -1 = 主回答
        if (!followUps.isEmpty() && followUps.get(followUps.size() - 1).getStr("answer") != null) {
            followUpIndex = followUps.size() - 1;
        } else if (currentQ.getFollowUpQuestion() != null && currentQ.getFollowUpAnswer() != null) {
            followUpIndex = 0;
        }
        boolean isFollowUp = followUpIndex >= 0;
        String answer;
        String questionText;
        if (isFollowUp) {
            JSONObject fu = followUps.isEmpty() ? null
                    : followUps.get(Math.min(followUpIndex, followUps.size() - 1));
            questionText = fu != null ? fu.getStr("question") : currentQ.getFollowUpQuestion();
            answer = fu != null ? fu.getStr("answer") : currentQ.getFollowUpAnswer();
        } else {
            questionText = currentQ.getQuestion();
            answer = currentQ.getUserAnswer();
        }
        JSONObject scoreResult = runEvaluator(questionText,
                currentQ.getExpectedPoints(), answer, isFollowUp,
                currentQ.getQuestionType());

        // 7. 更新题目评分（追问评分写入链上对应层，第 1 层镜像旧列）
        BigDecimal totalScore = new BigDecimal(scoreResult.getInt("total_score"));
        if (isFollowUp) {
            if (!followUps.isEmpty()) {
                JSONObject fu = followUps.get(Math.min(followUpIndex, followUps.size() - 1));
                fu.set("score", totalScore.intValue());
                fu.set("feedback", scoreResult.getStr("feedback"));
                saveFollowUps(currentQ, followUps);
            }
            if (followUpIndex == 0) {
                currentQ.setFollowUpScore(totalScore);
                currentQ.setFollowUpFeedback(scoreResult.getStr("feedback"));
                currentQ.setFollowUpAnsweredAt(LocalDateTime.now());
            }
        } else {
            currentQ.setScore(totalScore);
            currentQ.setScoreBreakdown(JSONUtil.toJsonStr(scoreResult));
            currentQ.setFeedback(scoreResult.getStr("feedback"));
            currentQ.setSupplement(scoreResult.getStr("supplement"));
            currentQ.setAnsweredAt(LocalDateTime.now());
        }
        questionMapper.updateById(currentQ);

        messageSink.accept(buildScoreVO(currentQ, scoreResult, isFollowUp));
        saveChatMessage(chatHistory, "assistant",
                buildScoreDisplay(currentQ, scoreResult, isFollowUp));

        // 7.5 评分完成 → AWAITING_DECISION
        transitionState(record, AgentState.EVALUATING, AgentState.AWAITING_DECISION);

        // 8. Orchestrator 决策 → NEXT_QUESTION / FOLLOW_UP / FINISH（基于内容评估）
        JSONObject followUpAssessment = scoreResult.getJSONObject("follow_up_assessment");
        JSONObject decision = runOrchestrator(questionCount, followUpDepth,
                totalScore.intValue(), "EVALUATED", followUpAssessment);
        String action = decision.getStr("action");
        log.info("Orchestrator 评分后决策: action={}, reason={}, followUpAssessment={}",
                action, decision.getStr("reason"), followUpAssessment);

        // 9. 决策修正 —— 硬约束由代码保证，不依赖 LLM（最少题量/追问上限/总轮次上限）
        action = resolveAction(action, questionCount, followUpDepth);

        // 10. 执行决策（状态保持 AWAITING_DECISION，动作完成后统一转 AWAITING_ANSWER）
        switch (action) {
            case "FOLLOW_UP": {
                JSONObject followUpResult = runInterviewer(record, "SAME", "",
                        currentQ.getQuestion(), answer,
                        scoreResult.getStr("feedback"),
                        followUpAssessment != null ? followUpAssessment.getStr("suggestion") : null,
                        followUpDepth + 1);
                // 追问链追加一层；第 1 层镜像旧列（兼容 pipeline 与 resume 逻辑）
                List<JSONObject> chain = loadFollowUps(currentQ);
                JSONObject fu = new JSONObject();
                fu.set("question", followUpResult.getStr("question"));
                chain.add(fu);
                saveFollowUps(currentQ, chain);
                if (chain.size() == 1) {
                    currentQ.setFollowUpQuestion(followUpResult.getStr("question"));
                }
                questionMapper.updateById(currentQ);

                messageSink.accept(buildFollowUpVO(currentQ, followUpResult.getStr("question")));
                saveChatMessage(chatHistory, "assistant",
                        "🔍 追问：" + followUpResult.getStr("question"));
                transitionState(record, AgentState.AWAITING_DECISION, AgentState.AWAITING_ANSWER);
                break;
            }
            case "NEXT_QUESTION": {
                JSONObject newQ = runInterviewer(record,
                        scoreToDifficultyHint(totalScore.intValue()),
                        buildInterviewContext(questions),
                        null, null, null, null, 0);
                InterviewQuestion nq = saveQuestion(recordId, newQ, questionCount + 1);
                record.setQuestionCount(questionCount + 1);

                messageSink.accept(buildQuestionVO(nq));
                saveChatMessage(chatHistory, "assistant", buildQuestionDisplay(nq));
                transitionState(record, AgentState.AWAITING_DECISION, AgentState.AWAITING_ANSWER);
                break;
            }
            default: {
                if (!"FINISH".equals(action)) {
                    log.warn("Orchestrator 返回未知动作: {}，默认结束", action);
                }
                ChatMessageVO finishVO = executeFinish(record, questions);
                messageSink.accept(finishVO);
                saveChatMessage(chatHistory, "assistant",
                        "面试结束。综合评分：" + record.getAvgScore() + "分");
            }
        }

        // 10. 持久化（条件更新：并发下若已被 abort 置为 COMPLETED，本轮对话历史放弃写入，不覆盖结束状态）
        record.setConversationHistory(JSONUtil.toJsonStr(chatHistory));
        recordMapper.update(record, new LambdaUpdateWrapper<InterviewRecord>()
                .eq(InterviewRecord::getId, recordId)
                .ne(InterviewRecord::getAgentState, "COMPLETED"));
    }

    /** 校验 Agent 对话请求：归属、状态机、消息非空（同步/流式共用） */
    private InterviewRecord validateAgentChat(Long userId, Long recordId, String userMessage) {
        InterviewRecord record = recordMapper.selectById(recordId);
        if (record == null) throw new BusinessException(ResultCode.INTERVIEW_NOT_FOUND);
        if (!record.getUserId().equals(userId))
            throw new BusinessException(ResultCode.INTERVIEW_NOT_BELONG);
        if ("COMPLETED".equals(record.getStatus()))
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
        if (!"AGENT".equals(record.getMode()))
            throw new BusinessException(ResultCode.BAD_REQUEST, "该面试不是Agent模式");

        // 状态机校验 —— 只有 AWAITING_ANSWER 状态才能提交回答（__resume__ 恢复会话除外）
        String currentState = record.getAgentState();
        if (currentState != null && !AgentState.AWAITING_ANSWER.name().equals(currentState)
                && !"__resume__".equals(userMessage)) {
            log.warn("非法状态提交回答: recordId={}, state={}", recordId, currentState);
            String msg = AgentState.EVALUATING.name().equals(currentState)
                    ? "AI 正在评分，请稍候"
                    : "AI 正在决策下一题，请稍候";
            throw new BusinessException(ResultCode.BAD_REQUEST, msg);
        }
        if (userMessage == null || userMessage.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "消息不能为空");
        }
        return record;
    }

    @Override
    public SseEmitter streamAgentChat(Long userId, Long recordId, String userMessage) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        InterviewRecord record;
        try {
            record = validateAgentChat(userId, recordId, userMessage);
            // __resume__ 不调 LLM，同步返回（顺带修复僵尸状态）
            if ("__resume__".equals(userMessage)) {
                recoverZombieState(recordId);
                AgentChatResponse resume = buildResumeResponse(record, recordId);
                for (ChatMessageVO vo : resume.getMessages()) {
                    sendSSEEvent(emitter, "message", vo);
                }
                sendSSEEvent(emitter, "status", buildStatusPayload(record));
                emitter.complete();
                return emitter;
            }
        } catch (Exception e) {
            sendSSEEvent(emitter, "error", Map.of(
                    "message", e.getMessage() != null ? e.getMessage() : "请求无效"));
            emitter.complete();
            return emitter;
        }
        // 异步执行主流程：每个展示消息逐条推送，最后推状态
        CompletableFuture.runAsync(() -> {
            // 心跳线程：LLM 调用期间无 SSE 输出，SseEmitter 空闲超时会断流（前端收不到结果），
            // 每 30s 发 comment 事件保活；主流程结束或连接断开即停
            AtomicBoolean keepAlive = new AtomicBoolean(true);
            Thread heartbeat = new Thread(() -> {
                while (keepAlive.get()) {
                    try {
                        Thread.sleep(HEARTBEAT_INTERVAL_MS);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (!sendHeartbeat(emitter)) {
                        return; // 连接已断开，停止心跳
                    }
                }
            }, "agent-sse-heartbeat");
            heartbeat.setDaemon(true);
            heartbeat.start();
            try {
                runAgentTurn(record, recordId, userMessage, vo -> sendSSEEvent(emitter, "message", vo));
                sendSSEEvent(emitter, "status", buildStatusPayload(record));
                emitter.complete();
            } catch (Exception e) {
                log.error("Agent 流式对话失败: recordId={}", recordId, e);
                // 状态可能已推进到 EVALUATING/AWAITING_DECISION（异步线程非事务），
                // 恢复为可回答状态，避免面试永久卡死
                recoverZombieState(recordId);
                sendSSEEvent(emitter, "error", Map.of(
                        "message", e.getMessage() != null ? e.getMessage() : "AI 处理失败，请重试"));
                emitter.complete();
            } finally {
                keepAlive.set(false);
                heartbeat.interrupt();
            }
        });
        return emitter;
    }

    /**
     * 构建 SSE status 事件载荷 —— null 安全（Map.of 禁止 null 值，totalScore 为 null 时直接 NPE，
     * 曾导致每轮对话正常推完消息后必弹错误，2026-08-11 验收发现）。
     * totalScore 为 null（面试未结束）时不携带该键：前端以 status.totalScore != null
     * 判断是否展示"面试结束评分"，塞 0 替代 null 会误触发结束消息。
     */
    private static Map<String, Object> buildStatusPayload(InterviewRecord record) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("status", record.getStatus());
        if (record.getAvgScore() != null) {
            payload.put("avgScore", record.getAvgScore());
        }
        return payload;
    }

    /** 发送 SSE 事件（发送失败仅记日志，不打断主流程） */
    private void sendSSEEvent(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data));
        } catch (Exception e) {
            log.warn("SSE 事件发送失败: event={}", name, e);
        }
    }

    /**
     * 发送 SSE 心跳（comment 事件，前端按 SSE 规范天然忽略）。
     * 返回 false 表示连接已断开，调用方应停止心跳。
     */
    private boolean sendHeartbeat(SseEmitter emitter) {
        try {
            emitter.send(SseEmitter.event().comment("keepalive"));
            return true;
        } catch (Exception e) {
            log.debug("SSE 心跳发送失败（连接已断开）: {}", e.getMessage());
            return false;
        }
    }

    // ==================== 三个 Agent 方法 ====================

    /**
     * Orchestrator Agent — 流程调度 (temperature 0.5)
     * <p>
     * 输入最近一轮的追问评估（follow_up_assessment），基于回答内容决策。
     */
    private JSONObject runOrchestrator(int questionCount, int followUpDepth,
                                        Integer lastScore, String lastAction,
                                        JSONObject followUpAssessment) {
        String systemPrompt = PromptTemplate.buildOrchestratorSystemPrompt();
        String userPrompt = PromptTemplate.buildOrchestratorUserPrompt(
                questionCount, followUpDepth, lastScore, lastAction,
                followUpAssessment != null ? followUpAssessment.toString() : null);
        String raw = deepSeekClient.chat(systemPrompt, userPrompt, 0.5);
        return parseAgentJson(raw, "Orchestrator");
    }

    /**
     * Interviewer Agent — 出题 (temperature 0.7)
     * <p>
     * 两种模式：
     * - 普通出题：followUpOriginalQuestion 为 null
     * - 追问出题：followUpOriginalQuestion 非 null（followUpSuggestion 为评估建议的追问方向）
     */
    private JSONObject runInterviewer(InterviewRecord record, String difficultyHint,
                                       String previousSummary,
                                       String followUpOriginalQuestion,
                                       String followUpUserAnswer,
                                       String evaluatorFeedback,
                                       String followUpSuggestion,
                                       int followUpDepth) {
        String systemPrompt = PromptTemplate.buildInterviewerSystemPrompt(
                record.getPosition(), record.getCompany(),
                record.getDifficulty(), record.getResumeContent(),
                record.getJdContent());

        String userPrompt;
        if (followUpOriginalQuestion != null) {
            userPrompt = PromptTemplate.buildInterviewerFollowUpPrompt(
                    followUpOriginalQuestion, followUpUserAnswer,
                    evaluatorFeedback, followUpSuggestion, followUpDepth);
        } else {
            userPrompt = PromptTemplate.buildInterviewerQuestionPrompt(
                    record.getQuestionCount() + 1, difficultyHint, previousSummary);
        }

        String raw = deepSeekClient.chat(systemPrompt, userPrompt, 0.7);
        return parseAgentJson(raw, "Interviewer");
    }

    /**
     * Evaluator Agent — 评分 (temperature 0.2)
     * <p>
     * questionType 决定评分维度：BEHAVIOR 行为题评结构/具体性/反思，其他题型评正确性/深度/表达。
     */
    /**
     * Evaluator 评分 — 纯函数（temperature 固定 0.2 保证一致性）。
     * 包级可见：供 AgentScoreStabilityTest 复用做重复评分稳定性评测。
     */
    JSONObject runEvaluator(String question, String expectedPoints,
                            String userAnswer, boolean isFollowUp,
                            String questionType) {
        String systemPrompt = PromptTemplate.buildEvaluatorSystemPrompt(questionType);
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
            if (getCurrentFollowUpQuestion(q) != null) return q;
        }
        for (int i = questions.size() - 1; i >= 0; i--) {
            InterviewQuestion q = questions.get(i);
            if (q.getUserAnswer() == null) return q;
        }
        // 所有题都答了，返回最后一题
        return questions.get(questions.size() - 1);
    }

    /**
     * 决策修正 —— 硬约束兜底，不依赖 LLM。
     * 保证：题量不足最少题数不结束 / 追问不超过上限 / 总轮次不超过上限
     */
    static String resolveAction(String action, int questionCount, int followUpDepth) {
        if ("FINISH".equals(action) && questionCount < MIN_QUESTIONS_BEFORE_FINISH) {
            return "NEXT_QUESTION";
        }
        if ("FOLLOW_UP".equals(action) && followUpDepth >= MAX_FOLLOW_UP_DEPTH) {
            return "NEXT_QUESTION";
        }
        if ("NEXT_QUESTION".equals(action) && questionCount >= MAX_TOTAL_ROUNDS) {
            return "FINISH";
        }
        return action;
    }

    /**
     * 计算当前题目的追问层数（含未答的当前追问）。
     * 第 1 层存旧列，第 2 层及以上存 follow_ups 链。
     */
    static int countFollowUpDepth(InterviewQuestion q) {
        if (q.getFollowUpQuestion() == null) return 0;
        if (q.getFollowUpAnswer() == null) return 1; // 第 1 层追问已出未答
        List<JSONObject> followUps = loadFollowUps(q);
        return followUps.size() > 1 ? 2 : 1; // 第 1 层已答，链上有第 2 层则为 2
    }

    /**
     * 当前在等的追问文本：
     * 追问链最后一项未答 → 返回该追问；第 1 层追问未答（含老数据）→ 返回第 1 层；否则 null（等主回答）
     */
    static String getCurrentFollowUpQuestion(InterviewQuestion q) {
        if (q.getFollowUpQuestion() == null) return null;
        List<JSONObject> followUps = loadFollowUps(q);
        if (!followUps.isEmpty()) {
            JSONObject last = followUps.get(followUps.size() - 1);
            if (last.getStr("answer") == null) return last.getStr("question");
            return null;
        }
        // 老数据：第 1 层追问只存旧列
        if (q.getFollowUpAnswer() == null) return q.getFollowUpQuestion();
        return null;
    }

    /** 解析追问链 JSON（异常返回空列表，不影响主流程） */
    static List<JSONObject> loadFollowUps(InterviewQuestion q) {
        List<JSONObject> list = new ArrayList<>();
        if (q.getFollowUps() == null || q.getFollowUps().isEmpty()) return list;
        try {
            JSONArray arr = JSONUtil.parseArray(q.getFollowUps());
            for (Object o : arr) {
                if (o instanceof JSONObject) list.add((JSONObject) o);
            }
        } catch (Exception e) {
            log.warn("解析追问链失败: questionId={}", q.getId(), e);
        }
        return list;
    }

    /** 序列化追问链并写回实体 */
    static void saveFollowUps(InterviewQuestion q, List<JSONObject> followUps) {
        q.setFollowUps(JSONUtil.toJsonStr(followUps));
    }

    /** 分数 → 难度建议 */
    private String scoreToDifficultyHint(int score) {
        if (score >= 85) return "HARDER";
        if (score < 60) return "EASIER";
        return "SAME";
    }

    /**
     * 构建 Interviewer 出题上下文 —— 滚动摘要策略：
     * - 近 2 题：完整题目 + 得分 + 评分反馈要点（让 Interviewer 基于近期表现调整下题难度/方向）
     * - 更早题目：一行压缩（题型 + 截断题目 + 得分），仅用于避免重复出题
     */
    private String buildInterviewContext(List<InterviewQuestion> questions) {
        if (questions.isEmpty()) return "";
        int n = questions.size();
        int recentWindow = Math.min(2, n);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n - recentWindow; i++) {
            InterviewQuestion q = questions.get(i);
            sb.append("- [").append(q.getQuestionType()).append("] ")
                    .append(truncate(q.getQuestion(), 30));
            if (q.getScore() != null) sb.append(" 得分:").append(q.getScore());
            sb.append("\n");
        }
        for (int i = n - recentWindow; i < n; i++) {
            InterviewQuestion q = questions.get(i);
            sb.append("- [").append(q.getQuestionType()).append("] ")
                    .append(q.getQuestion());
            if (q.getScore() != null) sb.append(" 得分:").append(q.getScore());
            sb.append("\n");
            if (q.getFeedback() != null && !q.getFeedback().isEmpty()) {
                sb.append("  - 近期表现反馈：").append(truncate(q.getFeedback(), 120)).append("\n");
            }
        }
        return sb.toString();
    }

    /** 截断长文本，超过 maxLen 时补省略号 */
    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() > maxLen ? s.substring(0, maxLen) + "..." : s;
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
        record.setAvgScore(avgScore);
        record.setStatus("COMPLETED");
        record.setAgentState(AgentState.COMPLETED.name());
        record.setFinishedAt(LocalDateTime.now());
        // 条件更新：并发 abort 已提前结束（status=COMPLETED）时，本轮正式结束放弃写入
        int updated = recordMapper.update(record, new LambdaUpdateWrapper<InterviewRecord>()
                .eq(InterviewRecord::getId, record.getId())
                .ne(InterviewRecord::getStatus, "COMPLETED"));
        if (updated == 0) {
            log.warn("面试已被并发中止，放弃正常结束写入: recordId={}", record.getId());
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
        }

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
            List<JSONObject> chain = loadFollowUps(q);
            if (q.getFollowUpQuestion() != null && chain.isEmpty()) {
                // 老数据：第 1 层追问只存旧列 → 包装为单元素链
                JSONObject fu = new JSONObject();
                fu.set("question", q.getFollowUpQuestion());
                fu.set("answer", q.getFollowUpAnswer());
                fu.set("score", q.getFollowUpScore());
                fu.set("feedback", q.getFollowUpFeedback());
                chain.add(fu);
            }
            if (!chain.isEmpty()) {
                item.set("followUps", chain); // 完整追问链
            }
            arr.add(item);
        }
        return arr.toString();
    }

    // ==================== 状态机 + 恢复 + 中止 ====================

    /**
     * 状态跳转 —— 白名单校验 + CAS 条件更新（并发抢锁）+ 立即持久化。
     * 非法跳转直接抛异常，不依赖 LLM 判断；
     * 条件更新保证"数据库当前状态 == from"才允许跳转，两个并发请求同时提交时
     * 只有一个能抢到锁，另一个抛 AGENT_STATE_CONFLICT，杜绝双重评分/双重出题。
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
        // CAS：仅当数据库当前状态仍为 from 时才写入，防止并发请求互相覆盖
        int updated = recordMapper.update(null, new LambdaUpdateWrapper<InterviewRecord>()
                .eq(InterviewRecord::getId, record.getId())
                .eq(InterviewRecord::getAgentState, from.name())
                .set(InterviewRecord::getAgentState, to.name()));
        if (updated == 0) {
            log.error("状态跳转冲突（并发提交）: recordId={}, 期望从 {} 跳转到 {}，数据库状态已被抢先更新",
                    record.getId(), from, to);
            throw new BusinessException(ResultCode.AGENT_STATE_CONFLICT);
        }
        record.setAgentState(to.name());
        log.debug("状态跳转: recordId={}, {} → {}", record.getId(), from, to);
    }

    /**
     * 僵尸状态恢复：SSE 异步线程 AI 中途失败后状态可能永久卡 EVALUATING/AWAITING_DECISION，
     * 统一恢复为 AWAITING_ANSWER（可继续作答）。条件更新行数 0 = 未卡住或已结束，无需处理。
     */
    private void recoverZombieState(Long recordId) {
        recordMapper.update(null, new LambdaUpdateWrapper<InterviewRecord>()
                .eq(InterviewRecord::getId, recordId)
                .in(InterviewRecord::getAgentState,
                        AgentState.EVALUATING.name(), AgentState.AWAITING_DECISION.name())
                .set(InterviewRecord::getAgentState, AgentState.AWAITING_ANSWER.name()));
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
            String pendingFU = getCurrentFollowUpQuestion(currentQ);
            if (pendingFU != null) {
                messages.add(buildFollowUpVO(currentQ, pendingFU));
            } else if (currentQ.getUserAnswer() == null) {
                messages.add(buildQuestionVO(currentQ));
            }
        }
        log.info("resume 恢复会话: recordId={}, state={}", recordId, record.getAgentState());
        return new AgentChatResponse(recordId, messages, record.getStatus(), record.getAvgScore());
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

        record.setAvgScore(avgScore);
        record.setStatus("COMPLETED");
        record.setAgentState(AgentState.COMPLETED.name());
        record.setFinishedAt(LocalDateTime.now());
        record.setReport("面试已提前结束。完成了 " + answeredCount + " 题，平均分：" + avgScore);
        // 条件更新：并发正常结束先落库（status=COMPLETED）时中止放弃，互斥不覆盖
        int updated = recordMapper.update(record, new LambdaUpdateWrapper<InterviewRecord>()
                .eq(InterviewRecord::getId, recordId)
                .ne(InterviewRecord::getStatus, "COMPLETED"));
        if (updated == 0) {
            log.warn("abort 被并发正常结束抢占，放弃中止: recordId={}", recordId);
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
        }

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
        vo.setQuestionType(q.getQuestionType());
        vo.setScore(new BigDecimal(score.getInt("total_score")));
        // BEHAVIOR 行为题评结构/具体性/反思，其他题型评正确性/深度/表达
        boolean behavior = "BEHAVIOR".equals(q.getQuestionType());
        vo.setCorrectness(behavior ? score.getInt("structure") : score.getInt("correctness"));
        vo.setDepth(behavior ? score.getInt("specificity") : score.getInt("depth"));
        vo.setExpression(behavior ? score.getInt("reflection") : score.getInt("expression"));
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
        // BEHAVIOR 行为题评结构/具体性/反思，其他题型评正确性/深度/表达
        boolean behavior = "BEHAVIOR".equals(q.getQuestionType());
        String d1 = behavior ? "结构" : "正确性";
        String d2 = behavior ? "具体性" : "深度";
        String d3 = behavior ? "反思" : "表达";
        String k1 = behavior ? "structure" : "correctness";
        String k2 = behavior ? "specificity" : "depth";
        String k3 = behavior ? "reflection" : "expression";
        return (isFollowUp ? "📊 追问评分：" : "📊 评分：")
                + score.getInt("total_score") + "分 | "
                + d1 + score.getInt(k1)
                + " " + d2 + score.getInt(k2)
                + " " + d3 + score.getInt(k3)
                + "\n" + score.getStr("feedback");
    }
}
