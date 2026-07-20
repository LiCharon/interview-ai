package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.interviewai.utils.DeepSeekClient.ToolCall;
import com.interviewai.utils.DeepSeekClient.ToolCallResponse;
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
 * Agent 模式面试实现 — AI 通过 Function Calling 自主控制面试流程
 *
 * 核心流程：
 * 1. start: 创建记录 → 发送 system prompt → AI 调 ask_question → 存题 → 返回
 * 2. chat:  加载历史 → 追加用户消息 → 循环调用 AI → 执行 tool_calls → 保存 → 返回
 */
@Slf4j
@Service
public class AgentInterviewServiceImpl implements AgentInterviewService {

    private static final int MAX_LOOP = 10;

    @Resource
    private InterviewRecordMapper recordMapper;

    @Resource
    private InterviewQuestionMapper questionMapper;

    @Resource
    private DeepSeekClient deepSeekClient;

    @Resource
    private AiService aiService;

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
        record.setQuestionCount(0); // Agent 模式不预设题目数
        record.setMode("AGENT");
        record.setStatus("IN_PROGRESS");
        record.setStartedAt(LocalDateTime.now());

        recordMapper.insert(record);
        log.info("Agent 面试创建: recordId={}", record.getId());

        // 2. 构建 messages 和 tools
        String systemPrompt = PromptTemplate.buildAgentSystemPrompt(
                request.getPosition(), request.getCompany(),
                request.getDifficulty(), request.getResumeContent());
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));

        List<Map<String, Object>> tools = PromptTemplate.buildAgentTools();

        // 3. 首次调用 AI — 让它出第一题
        ToolCallResponse resp = deepSeekClient.chatWithTools(messages, tools, 0.7);

        // 4. 解析 tool_calls
        List<ChatMessageVO> responseMessages = new ArrayList<>();
        ChatMessageVO contentMsg = buildContentMsg(resp.getContent());
        if (contentMsg != null) {
            responseMessages.add(contentMsg);
        }

        if (resp.hasToolCalls()) {
            for (ToolCall tc : resp.getToolCalls()) {
                appendAssistantMessage(messages, resp.getContent(), resp.getToolCalls());
                ChatMessageVO toolMsg = executeTool(tc, record.getId(), messages);
                if (toolMsg != null) {
                    responseMessages.add(toolMsg);
                }
            }
        }

        // 5. 保存对话历史
        record.setConversationHistory(JSONUtil.toJsonStr(messages));
        recordMapper.updateById(record);

        return new AgentChatResponse(record.getId(), responseMessages, record.getStatus(), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentChatResponse agentChat(Long userId, Long recordId, String userMessage) {
        // 1. 校验面试记录
        InterviewRecord record = recordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(ResultCode.INTERVIEW_NOT_FOUND);
        }
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.INTERVIEW_NOT_BELONG);
        }
        if ("COMPLETED".equals(record.getStatus())) {
            throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
        }
        if (!"AGENT".equals(record.getMode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该面试不是Agent模式");
        }

        // 2. 加载对话历史
        List<Map<String, Object>> messages = parseHistory(record.getConversationHistory());
        messages.add(Map.of("role", "user", "content", userMessage));

        List<Map<String, Object>> tools = PromptTemplate.buildAgentTools();

        // 3. 循环调用 AI
        List<ChatMessageVO> responseMessages = new ArrayList<>();
        int loopCount = 0;
        boolean finished = false;

        while (loopCount < MAX_LOOP && !finished) {
            loopCount++;
            log.info("Agent 循环第{}轮: recordId={}", loopCount, recordId);

            ToolCallResponse resp = deepSeekClient.chatWithTools(messages, tools, 0.7);

            // 添加文本消息
            ChatMessageVO contentMsg = buildContentMsg(resp.getContent());
            if (contentMsg != null) {
                responseMessages.add(contentMsg);
            }

            if (resp.hasToolCalls()) {
                // 把 assistant 消息（含 tool_calls）追加到历史
                appendAssistantMessage(messages, resp.getContent(), resp.getToolCalls());

                for (ToolCall tc : resp.getToolCalls()) {
                    ChatMessageVO toolMsg;
                    if ("finish_interview".equals(tc.getName())) {
                        toolMsg = executeFinishInterview(tc, record, messages);
                        finished = true;
                    } else {
                        toolMsg = executeTool(tc, record.getId(), messages);
                    }
                    if (toolMsg != null) {
                        responseMessages.add(toolMsg);
                    }
                }
            } else {
                // AI 没有调工具，只是发了一段文字（如打招呼），等用户输入
                appendAssistantMessage(messages, resp.getContent(), null);
                break;
            }
        }

        if (loopCount >= MAX_LOOP && !finished) {
            log.warn("Agent 循环次数超限: recordId={}", recordId);
        }

        // 4. 保存对话历史
        record.setConversationHistory(JSONUtil.toJsonStr(messages));
        recordMapper.updateById(record);

        return new AgentChatResponse(recordId, responseMessages, record.getStatus(), record.getTotalScore());
    }

    // ==================== 私有方法 ====================

    /** 构建纯文字消息（无 action） */
    private ChatMessageVO buildContentMsg(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setContent(content);
        return vo;
    }

    /** 执行工具调用（ask_question / evaluate_answer） */
    private ChatMessageVO executeTool(ToolCall tc, Long recordId, List<Map<String, Object>> messages) {
        try {
            JSONObject args = JSONUtil.parseObj(tc.getArguments());
            String resultJson;

            switch (tc.getName()) {
                case "ask_question": {
                    // 创建题目
                    InterviewQuestion q = new InterviewQuestion();
                    q.setRecordId(recordId);
                    q.setQuestion(args.getStr("question"));
                    q.setQuestionType(args.getStr("question_type"));
                    JSONArray points = args.getJSONArray("expected_points");
                    q.setExpectedPoints(points != null ? JSONUtil.toJsonStr(points) : "[]");

                    // 计算题号
                    long count = questionMapper.selectCount(
                            new LambdaQueryWrapper<InterviewQuestion>()
                                    .eq(InterviewQuestion::getRecordId, recordId));
                    q.setQuestionOrder((int) count + 1);

                    questionMapper.insert(q);

                    // 更新 record 的 questionCount
                    InterviewRecord record = recordMapper.selectById(recordId);
                    record.setQuestionCount((int) count + 1);
                    recordMapper.updateById(record);

                    resultJson = JSONUtil.toJsonStr(Map.of("success", true, "questionId", q.getId()));
                    log.info("Agent 出题: questionId={}, type={}", q.getId(), q.getQuestionType());

                    // tool result message
                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", tc.getId());
                    toolMsg.put("content", resultJson);
                    messages.add(toolMsg);

                    // 返回给前端
                    ChatMessageVO vo = new ChatMessageVO();
                    vo.setRole("assistant");
                    vo.setActionType("ask_question");
                    vo.setQuestionId(q.getId());
                    vo.setQuestion(q.getQuestion());
                    vo.setQuestionType(q.getQuestionType());
                    return vo;
                }

                case "evaluate_answer": {
                    // 找到最新未评分的题目进行评分
                    List<InterviewQuestion> questions = questionMapper.selectList(
                            new LambdaQueryWrapper<InterviewQuestion>()
                                    .eq(InterviewQuestion::getRecordId, recordId)
                                    .orderByDesc(InterviewQuestion::getQuestionOrder));

                    InterviewQuestion target = null;
                    // 优先找 userAnswer 有值但 score 为 null 的（刚答完等待评分）
                    for (InterviewQuestion q : questions) {
                        if (q.getUserAnswer() != null && q.getScore() == null) {
                            target = q;
                            break;
                        }
                    }
                    // 其次找最近一条追问有答案但没评分的
                    if (target == null) {
                        for (InterviewQuestion q : questions) {
                            if (q.getFollowUpAnswer() != null && q.getFollowUpScore() == null) {
                                target = q;
                                break;
                            }
                        }
                    }
                    // 最后 fallback：找最近一条有 userAnswer 的
                    if (target == null) {
                        for (InterviewQuestion q : questions) {
                            if (q.getUserAnswer() != null) {
                                target = q;
                                break;
                            }
                        }
                    }

                    if (target == null) {
                        log.warn("evaluate_answer 找不到可评分的题目");
                        resultJson = JSONUtil.toJsonStr(Map.of("error", "找不到可评分的题目"));
                        Map<String, Object> toolMsg = new LinkedHashMap<>();
                        toolMsg.put("role", "tool");
                        toolMsg.put("tool_call_id", tc.getId());
                        toolMsg.put("content", resultJson);
                        messages.add(toolMsg);
                        return null;
                    }

                    BigDecimal score = new BigDecimal(args.getInt("score"));
                    String feedback = args.getStr("feedback");
                    String supplement = args.getStr("supplement");
                    String followUp = args.getStr("follow_up_question");

                    // 判断是评分主回答还是追问
                    if (target.getFollowUpAnswer() != null && target.getFollowUpScore() == null) {
                        // 评分追问
                        target.setFollowUpScore(score);
                        target.setFollowUpFeedback(feedback);
                        target.setFollowUpAnsweredAt(LocalDateTime.now());
                    } else {
                        // 评分主回答
                        target.setScore(score);
                        target.setScoreBreakdown(JSONUtil.toJsonStr(args));
                        target.setFeedback(feedback);
                        target.setSupplement(supplement);
                        target.setFollowUpQuestion("null".equals(followUp) || followUp == null ? null : followUp);
                        if (target.getUserAnswer() == null) {
                            target.setUserAnswer("(Agent 模式自动记录)");
                        }
                        target.setAnsweredAt(LocalDateTime.now());
                    }

                    questionMapper.updateById(target);

                    resultJson = JSONUtil.toJsonStr(Map.of("score", score.intValue()));
                    log.info("Agent 评分: questionId={}, score={}, hasFollowUp={}",
                            target.getId(), score, followUp != null && !"null".equals(followUp));

                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", tc.getId());
                    toolMsg.put("content", resultJson);
                    messages.add(toolMsg);

                    ChatMessageVO vo = new ChatMessageVO();
                    vo.setRole("assistant");
                    vo.setActionType("evaluate_answer");
                    vo.setQuestionId(target.getId());
                    vo.setScore(score);
                    vo.setCorrectness(args.getInt("correctness"));
                    vo.setDepth(args.getInt("depth"));
                    vo.setExpression(args.getInt("expression"));
                    vo.setFeedback(feedback);
                    vo.setSupplement(supplement);
                    vo.setFollowUpQuestion("null".equals(followUp) || followUp == null ? null : followUp);
                    return vo;
                }

                default:
                    log.warn("未知 tool: {}", tc.getName());
                    resultJson = JSONUtil.toJsonStr(Map.of("error", "未知工具: " + tc.getName()));
                    Map<String, Object> toolMsg = new LinkedHashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", tc.getId());
                    toolMsg.put("content", resultJson);
                    messages.add(toolMsg);
                    return null;
            }
        } catch (Exception e) {
            log.error("Agent 工具执行异常: tool={}", tc.getName(), e);
            Map<String, Object> toolMsg = new LinkedHashMap<>();
            toolMsg.put("role", "tool");
            toolMsg.put("tool_call_id", tc.getId());
            toolMsg.put("content", JSONUtil.toJsonStr(Map.of("error", e.getMessage())));
            messages.add(toolMsg);
            return null;
        }
    }

    /** 执行 finish_interview — 生成报告并结束 */
    private ChatMessageVO executeFinishInterview(ToolCall tc, InterviewRecord record,
                                                   List<Map<String, Object>> messages) {
        JSONObject args = JSONUtil.parseObj(tc.getArguments());
        String summary = args.getStr("summary");

        // 查询所有题目
        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, record.getId())
                        .orderByAsc(InterviewQuestion::getQuestionOrder));

        // 构建 Q&A JSON
        JSONArray questionsJson = new JSONArray();
        BigDecimal totalScore = BigDecimal.ZERO;
        int answeredCount = 0;

        for (InterviewQuestion q : questions) {
            JSONObject item = new JSONObject();
            item.put("question", q.getQuestion());
            item.put("type", q.getQuestionType());
            item.put("answer", q.getUserAnswer() != null ? q.getUserAnswer() : "未作答");
            item.put("score", q.getScore());
            item.put("feedback", q.getFeedback());
            if (q.getFollowUpQuestion() != null) {
                JSONObject followUp = new JSONObject();
                followUp.put("question", q.getFollowUpQuestion());
                followUp.put("answer", q.getFollowUpAnswer());
                followUp.put("score", q.getFollowUpScore());
                followUp.put("feedback", q.getFollowUpFeedback());
                item.put("followUp", followUp);
            }
            questionsJson.add(item);

            if (q.getScore() != null) {
                totalScore = totalScore.add(q.getScore());
                answeredCount++;
            }
        }

        // 调用 AI 生成报告
        BigDecimal avgScore = answeredCount > 0
                ? totalScore.divide(new BigDecimal(answeredCount), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        String report;
        try {
            report = aiService.generateReport(
                    record.getPosition(), record.getCompany(),
                    record.getDifficulty(), record.getJobType(),
                    questionsJson.toString());
        } catch (Exception e) {
            log.error("Agent 报告生成失败", e);
            report = summary != null ? summary : "面试结束。平均分：" + avgScore;
        }

        // 更新 record
        record.setReport(report);
        record.setTotalScore(avgScore);
        record.setStatus("COMPLETED");
        record.setFinishedAt(LocalDateTime.now());
        recordMapper.updateById(record);

        // tool result message
        String resultJson = JSONUtil.toJsonStr(Map.of("done", true, "avgScore", avgScore));
        Map<String, Object> toolMsg = new LinkedHashMap<>();
        toolMsg.put("role", "tool");
        toolMsg.put("tool_call_id", tc.getId());
        toolMsg.put("content", resultJson);
        messages.add(toolMsg);

        log.info("Agent 面试结束: recordId={}, avgScore={}", record.getId(), avgScore);

        ChatMessageVO vo = new ChatMessageVO();
        vo.setRole("assistant");
        vo.setActionType("finish_interview");
        vo.setContent(summary);
        vo.setScore(avgScore);
        return vo;
    }

    /** 追加 assistant 消息（含可选的 tool_calls）到对话历史 */
    @SuppressWarnings("unchecked")
    private void appendAssistantMessage(List<Map<String, Object>> messages, String content,
                                         List<ToolCall> toolCalls) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("role", "assistant");
        msg.put("content", content != null ? content : "");

        if (toolCalls != null && !toolCalls.isEmpty()) {
            List<Map<String, Object>> tcList = new ArrayList<>();
            for (ToolCall tc : toolCalls) {
                Map<String, Object> tcMap = new LinkedHashMap<>();
                tcMap.put("id", tc.getId());
                tcMap.put("type", "function");
                Map<String, Object> func = new LinkedHashMap<>();
                func.put("name", tc.getName());
                func.put("arguments", tc.getArguments());
                tcMap.put("function", func);
                tcList.add(tcMap);
            }
            msg.put("tool_calls", tcList);
        }

        messages.add(msg);
    }

    /** 解析 conversation_history JSON 为 messages 列表 */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseHistory(String historyJson) {
        if (historyJson == null || historyJson.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            JSONArray arr = JSONUtil.parseArray(historyJson);
            List<Map<String, Object>> messages = new ArrayList<>();
            for (int i = 0; i < arr.size(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Map<String, Object> msg = new LinkedHashMap<>();
                msg.put("role", obj.getStr("role"));
                msg.put("content", obj.getStr("content"));

                // 恢复 tool_calls 数组（如果有）
                JSONArray rawToolCalls = obj.getJSONArray("tool_calls");
                if (rawToolCalls != null && !rawToolCalls.isEmpty()) {
                    List<Map<String, Object>> tcList = new ArrayList<>();
                    for (int j = 0; j < rawToolCalls.size(); j++) {
                        JSONObject rtc = rawToolCalls.getJSONObject(j);
                        Map<String, Object> tcMap = new LinkedHashMap<>();
                        tcMap.put("id", rtc.getStr("id"));
                        tcMap.put("type", rtc.getStr("type"));
                        JSONObject func = rtc.getJSONObject("function");
                        tcMap.put("function", Map.of(
                                "name", func.getStr("name"),
                                "arguments", func.getStr("arguments")));
                        tcList.add(tcMap);
                    }
                    msg.put("tool_calls", tcList);
                }

                // 恢复 tool_call_id（tool 消息）
                String toolCallId = obj.getStr("tool_call_id");
                if (toolCallId != null && !toolCallId.isEmpty()) {
                    msg.put("tool_call_id", toolCallId);
                }

                messages.add(msg);
            }
            return messages;
        } catch (Exception e) {
            log.warn("解析对话历史失败", e);
            return new ArrayList<>();
        }
    }
}
