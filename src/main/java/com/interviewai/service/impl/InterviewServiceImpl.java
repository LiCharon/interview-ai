package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.common.BusinessException;
import com.interviewai.common.PageResult;
import com.interviewai.common.ResultCode;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AnswerResultResponse;
import com.interviewai.dto.response.FollowUpResultResponse;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.dto.response.WeakTopicResponse;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.service.InterviewService;
import com.interviewai.vo.InterviewDetailVO;
import com.interviewai.vo.KnowledgeVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 面试服务实现 — 核心业务逻辑
 *
 * 整个面试生命周期：创建 → 逐题作答 → 结束 → 查看报告
 */
@Slf4j
@Service
public class InterviewServiceImpl implements InterviewService {

    @Resource
    private InterviewRecordMapper recordMapper;

    @Resource
    private InterviewQuestionMapper questionMapper;

    @Resource
    private AiService aiService;

    @Resource
    private KnowledgeEntryMapper knowledgeEntryMapper;

    @Resource
    private HybridSearchService hybridSearchService;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /** 编程式事务：只包"数据库写"阶段（毫秒级），AI 调用在事务外，避免长占连接池 */
    @Resource
    private TransactionTemplate transactionTemplate;

    /** 幂等锁 key 前缀：idempotent:submit:{userId}:{recordId}（同一面试记录同时只允许一个 AI 操作） */
    private static final String IDEMPOTENT_KEY_PREFIX = "idempotent:submit:";

    /** 幂等锁 TTL：崩溃兜底（正常路径 finally 释放，不依赖 TTL） */
    private static final Duration IDEMPOTENT_LOCK_TTL = Duration.ofSeconds(60);

    // ==================== 1. 开始面试 ====================

    @Override
    public InterviewStartResponse startInterview(Long userId, InterviewStartRequest request) {
        // Step 1: 调 AI 生成题目（事务外：AI 最长 60s，不能占数据库连接；AI 失败不产生任何记录）
        JSONArray aiQuestions = aiService.generateQuestions(
                request.getPosition(),
                request.getCompany(),
                request.getDifficulty(),
                request.getJobType(),
                request.getQuestionCount(),
                request.getFocusAreas(),
                request.getJdContent(),
                request.getResumeContent()
        );

        // Step 2-3: 建记录 + 逐条插题（事务内，毫秒级，要么全成要么全没）
        // 注：AI 调用移出事务后，若落库失败会浪费一次 AI 调用（AI 无法回滚，可接受）
        InterviewStartResponse response = transactionTemplate.execute(status -> {
            // Step 2: 创建面试记录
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
            record.setQuestionCount(aiQuestions.size());
            record.setStatus("IN_PROGRESS");
            record.setStartedAt(LocalDateTime.now());

            recordMapper.insert(record);

            // Step 3: 逐条存入面试题目
            List<InterviewStartResponse.QuestionItem> questionItems = new ArrayList<>();

            for (int i = 0; i < aiQuestions.size(); i++) {
                JSONObject aiQ = aiQuestions.getJSONObject(i);

                InterviewQuestion question = new InterviewQuestion();
                question.setRecordId(record.getId());
                question.setQuestion(aiQ.getStr("question"));
                question.setQuestionType(aiQ.getStr("type"));
                // expectedPoints 存为 JSON 字符串，评分时才用，不返回给用户
                question.setExpectedPoints(JSONUtil.toJsonStr(aiQ.getJSONArray("expectedPoints")));
                question.setQuestionOrder(i + 1);

                questionMapper.insert(question);

                // 构建返回给前端的题目项（不含 expectedPoints）
                questionItems.add(InterviewStartResponse.QuestionItem.builder()
                        .questionId(question.getId())
                        .order(i + 1)
                        .question(question.getQuestion())
                        .type(question.getQuestionType())
                        .build());
            }

            return InterviewStartResponse.builder()
                    .recordId(record.getId())
                    .questions(questionItems)
                    .build();
        });

        log.info("面试记录创建成功: recordId={}, questionCount={}",
                response.getRecordId(), aiQuestions.size());
        return response;
    }

    // ==================== 2. 提交回答 ====================

    @Override
    public AnswerResultResponse submitAnswer(Long userId, Long recordId, Long questionId, String answer) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            // Step 1: 校验面试记录
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            // Step 2: 校验题目
            InterviewQuestion question = getQuestionWithCheck(questionId, recordId);
            if (question.getUserAnswer() != null) {
                throw new BusinessException(ResultCode.QUESTION_ALREADY_ANSWERED);
            }

            // Step 3: 调 AI 评分
            JSONObject scoreResult = aiService.scoreAnswer(
                    question.getQuestion(),
                    question.getExpectedPoints(),
                    answer
            );

            // Step 4: 更新题目
            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setUserAnswer(answer);
            question.setScore(totalScore);
            question.setScoreBreakdown(JSONUtil.toJsonStr(scoreResult));
            question.setFeedback(scoreResult.getStr("feedback"));
            question.setSupplement(scoreResult.getStr("supplement"));
            question.setFollowUpQuestion(scoreResult.getStr("followUpQuestion"));
            question.setAnsweredAt(LocalDateTime.now());

            questionMapper.updateById(question);
            log.info("题目评分完成: questionId={}, score={}", questionId, totalScore);

            return AnswerResultResponse.builder()
                    .totalScore(totalScore)
                    .correctness(scoreResult.getInt("correctness"))
                    .depth(scoreResult.getInt("depth"))
                    .expression(scoreResult.getInt("expression"))
                    .feedback(scoreResult.getStr("feedback"))
                    .supplement(scoreResult.getStr("supplement"))
                    .followUpQuestion("null".equals(scoreResult.getStr("followUpQuestion"))
                            ? null : scoreResult.getStr("followUpQuestion"))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 2.5 流式提交回答（SSE） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnswerResultResponse submitAnswerStream(Long userId, Long recordId,
                                                    Long questionId, String answer,
                                                    Consumer<String> onChunk) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            // Step 1: 校验
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            InterviewQuestion question = getQuestionWithCheck(questionId, recordId);
            if (question.getUserAnswer() != null) {
                throw new BusinessException(ResultCode.QUESTION_ALREADY_ANSWERED);
            }

            // Step 2: 流式 AI 评分
            JSONObject scoreResult = aiService.scoreAnswerStream(
                    question.getQuestion(),
                    question.getExpectedPoints(),
                    answer,
                    onChunk);

            // Step 3: 更新题目
            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setUserAnswer(answer);
            question.setScore(totalScore);
            question.setScoreBreakdown(JSONUtil.toJsonStr(scoreResult));
            question.setFeedback(scoreResult.getStr("feedback"));
            question.setSupplement(scoreResult.getStr("supplement"));
            question.setFollowUpQuestion(scoreResult.getStr("followUpQuestion"));
            question.setAnsweredAt(LocalDateTime.now());
            questionMapper.updateById(question);

            log.info("流式评分完成: questionId={}, score={}", questionId, totalScore);

            return AnswerResultResponse.builder()
                    .totalScore(totalScore)
                    .correctness(scoreResult.getInt("correctness"))
                    .depth(scoreResult.getInt("depth"))
                    .expression(scoreResult.getInt("expression"))
                    .feedback(scoreResult.getStr("feedback"))
                    .supplement(scoreResult.getStr("supplement"))
                    .followUpQuestion("null".equals(scoreResult.getStr("followUpQuestion"))
                            ? null : scoreResult.getStr("followUpQuestion"))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 3. 结束面试 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String finishInterview(Long userId, Long recordId) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            // Step 1: 校验
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            // Step 2: 查询所有题目
            List<InterviewQuestion> questions = questionMapper.selectList(
                    new LambdaQueryWrapper<InterviewQuestion>()
                            .eq(InterviewQuestion::getRecordId, recordId)
                            .orderByAsc(InterviewQuestion::getQuestionOrder));

            // Step 3: 汇总所有 Q&A 为 JSON（给 AI 生成报告用）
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
                questionsJson.add(item);

                if (q.getScore() != null) {
                    totalScore = totalScore.add(q.getScore());
                    answeredCount++;
                }
            }

            // Step 4: 调 AI 生成报告
            String report = aiService.generateReport(
                    record.getPosition(),
                    record.getCompany(),
                    record.getDifficulty(),
                    record.getJobType(),
                    questionsJson.toString()
            );

            // Step 5: 更新面试记录
            record.setReport(report);
            record.setTotalScore(answeredCount > 0
                    ? totalScore.divide(new BigDecimal(answeredCount), 2, BigDecimal.ROUND_HALF_UP)
                    : BigDecimal.ZERO);
            record.setStatus("COMPLETED");
            record.setFinishedAt(LocalDateTime.now());

            recordMapper.updateById(record);
            log.info("面试结束，报告生成完成: recordId={}, avgScore={}", recordId, record.getTotalScore());

            return report;
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 3.5 流式结束面试（SSE） ====================

    /**
     * 流式结束面试 — 边生成报告边推送给前端
     * <p>
     * 与 finishInterview 的区别：AI 报告通过 onChunk 回调实时推送，
     * 前端不需要等 30 秒，立刻能看到报告逐字生成。
     *
     * @param onChunk 每生成一段文字就回调一次（给 SSE 推送用）
     * @return 完成后的平均分字符串（给 SSE done 事件用）
     */
    @Transactional(rollbackFor = Exception.class)
    public String finishInterviewStream(Long userId, Long recordId,
                                        Consumer<String> onChunk) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            // Step 1: 校验
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            // Step 2: 查询所有题目
            List<InterviewQuestion> questions = questionMapper.selectList(
                    new LambdaQueryWrapper<InterviewQuestion>()
                            .eq(InterviewQuestion::getRecordId, recordId)
                            .orderByAsc(InterviewQuestion::getQuestionOrder));

            // Step 3: 汇总 Q&A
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
                questionsJson.add(item);

                if (q.getScore() != null) {
                    totalScore = totalScore.add(q.getScore());
                    answeredCount++;
                }
            }

            // Step 4: 流式生成报告
            String report = aiService.generateReportStream(
                    record.getPosition(),
                    record.getCompany(),
                    record.getDifficulty(),
                    record.getJobType(),
                    questionsJson.toString(),
                    onChunk  // 每生成一段文字就回调，由 Controller 推送给前端
            );

            // Step 5: 保存
            BigDecimal avgScore = answeredCount > 0
                    ? totalScore.divide(new BigDecimal(answeredCount), 2, BigDecimal.ROUND_HALF_UP)
                    : BigDecimal.ZERO;

            record.setReport(report);
            record.setTotalScore(avgScore);
            record.setStatus("COMPLETED");
            record.setFinishedAt(LocalDateTime.now());

            recordMapper.updateById(record);
            log.info("流式面试报告生成完成: recordId={}, avgScore={}", recordId, avgScore);

            return avgScore.toString();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 4. 查看面试详情 ====================

    @Override
    public InterviewDetailVO getInterviewDetail(Long userId, Long recordId) {
        InterviewRecord record = getRecordWithCheck(recordId, userId);

        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));

        // 统计已答题数
        int answeredCount = (int) questions.stream()
                .filter(q -> q.getUserAnswer() != null)
                .count();

        // 转换题目列表
        List<InterviewDetailVO.QuestionDetailVO> questionVOs = questions.stream()
                .map(q -> InterviewDetailVO.QuestionDetailVO.builder()
                        .questionId(q.getId())
                        .order(q.getQuestionOrder())
                        .question(q.getQuestion())
                        .type(q.getQuestionType())
                        .userAnswer(q.getUserAnswer())
                        .score(q.getScore())
                        .feedback(q.getFeedback())
                        .supplement(q.getSupplement())
                        .followUpQuestion(q.getFollowUpQuestion())
                        .followUps(q.getFollowUps())
                        .build())
                .collect(Collectors.toList());

        return InterviewDetailVO.builder()
                .recordId(record.getId())
                .position(record.getPosition())
                .company(record.getCompany())
                .difficulty(record.getDifficulty())
                .jobType(record.getJobType())
                .questionCount(record.getQuestionCount())
                .answeredCount(answeredCount)
                .totalScore(record.getTotalScore())
                .status(record.getStatus())
                .report(record.getReport())
                .startedAt(record.getStartedAt())
                .finishedAt(record.getFinishedAt())
                .questions(questionVOs)
                .build();
    }

    // ==================== 5. 面试历史 ====================

    @Override
    public PageResult<InterviewRecord> getHistory(Long userId, int page, int size) {
        Page<InterviewRecord> pageResult = recordMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<InterviewRecord>()
                        .eq(InterviewRecord::getUserId, userId)
                        .orderByDesc(InterviewRecord::getCreatedAt));

        return PageResult.of(
                pageResult.getTotal(),
                pageResult.getPages(),
                pageResult.getCurrent(),
                pageResult.getSize(),
                pageResult.getRecords());
    }

    // ==================== 6. 删除面试记录 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteInterview(Long userId, Long recordId) {
        // 先校验记录属于当前用户
        getRecordWithCheck(recordId, userId);
        // 删除关联的题目
        questionMapper.delete(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId));
        // 删除面试记录
        recordMapper.deleteById(recordId);
        log.info("面试记录已删除: recordId={}", recordId);
    }

    // ==================== 7. 追问回答 ====================

    @Override
    public FollowUpResultResponse submitFollowUp(Long userId, Long recordId,
                                                  Long questionId, String answer) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            // Step 1: 校验
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            InterviewQuestion question = getQuestionWithCheck(questionId, recordId);
            if (question.getFollowUpQuestion() == null
                    || "null".equals(question.getFollowUpQuestion())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "该题无追问");
            }
            if (question.getFollowUpAnswer() != null) {
                throw new BusinessException(ResultCode.QUESTION_ALREADY_ANSWERED);
            }

            // Step 2: AI 评分
            JSONObject scoreResult = aiService.scoreFollowUp(
                    question.getQuestion(),
                    question.getFollowUpQuestion(),
                    question.getExpectedPoints(),
                    answer);

            // Step 3: 更新题目
            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setFollowUpAnswer(answer);
            question.setFollowUpScore(totalScore);
            question.setFollowUpFeedback(scoreResult.getStr("feedback"));
            question.setFollowUpAnsweredAt(LocalDateTime.now());
            questionMapper.updateById(question);

            log.info("追问评分完成: questionId={}, followUpScore={}", questionId, totalScore);

            return FollowUpResultResponse.builder()
                    .totalScore(totalScore)
                    .feedback(scoreResult.getStr("feedback"))
                    .supplement(scoreResult.getStr("supplement"))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 7.5 流式提交追问（SSE） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FollowUpResultResponse submitFollowUpStream(Long userId, Long recordId,
                                                        Long questionId, String answer,
                                                        Consumer<String> onChunk) {
        tryAcquireSubmitLock(userId, recordId);
        try {
            InterviewRecord record = getRecordWithCheck(recordId, userId);
            if ("COMPLETED".equals(record.getStatus())) {
                throw new BusinessException(ResultCode.INTERVIEW_ALREADY_COMPLETED);
            }

            InterviewQuestion question = getQuestionWithCheck(questionId, recordId);
            if (question.getFollowUpQuestion() == null
                    || "null".equals(question.getFollowUpQuestion())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "该题无追问");
            }
            if (question.getFollowUpAnswer() != null) {
                throw new BusinessException(ResultCode.QUESTION_ALREADY_ANSWERED);
            }

            JSONObject scoreResult = aiService.scoreFollowUpStream(
                    question.getQuestion(),
                    question.getFollowUpQuestion(),
                    question.getExpectedPoints(),
                    answer,
                    onChunk);

            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setFollowUpAnswer(answer);
            question.setFollowUpScore(totalScore);
            question.setFollowUpFeedback(scoreResult.getStr("feedback"));
            question.setFollowUpAnsweredAt(LocalDateTime.now());
            questionMapper.updateById(question);

            log.info("流式追问评分完成: questionId={}, followUpScore={}", questionId, totalScore);

            return FollowUpResultResponse.builder()
                    .totalScore(totalScore)
                    .feedback(scoreResult.getStr("feedback"))
                    .supplement(scoreResult.getStr("supplement"))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 8. 薄弱点分析 ====================

    @Override
    public List<WeakTopicResponse> getWeakTopics(Long userId, Long recordId) {
        InterviewRecord record = getRecordWithCheck(recordId, userId);

        // 如果已缓存，直接返回
        if (record.getWeakTopicsJson() != null && !record.getWeakTopicsJson().isEmpty()) {
            return parseWeakTopics(record.getWeakTopicsJson());
        }

        // 查询所有题目
        List<InterviewQuestion> questions = questionMapper.selectList(
                new LambdaQueryWrapper<InterviewQuestion>()
                        .eq(InterviewQuestion::getRecordId, recordId)
                        .orderByAsc(InterviewQuestion::getQuestionOrder));

        // 汇总 Q&A
        JSONArray questionsJson = buildQuestionsJson(questions);

        // AI 分析
        JSONArray weakTopicsJson = aiService.analyzeWeakTopics(questionsJson.toString());

        // 缓存到记录
        record.setWeakTopicsJson(weakTopicsJson.toString());
        recordMapper.updateById(record);

        return parseWeakTopics(weakTopicsJson);
    }

    // ==================== 9. 薄弱点匹配知识库 ====================

    @Override
    public Map<String, Object> matchKnowledgeNotes(Long userId, Long recordId) {
        // Step 1: 获取薄弱点
        List<WeakTopicResponse> weakTopics = getWeakTopics(userId, recordId);

        // Step 2: 对每个薄弱点在知识库中搜索
        for (WeakTopicResponse wt : weakTopics) {
            List<KnowledgeVO> matched = hybridSearchService.hybridSearch(
                    wt.getTopic(), userId, 3);
            wt.setMatchedNotes(matched);
            wt.setMatchedNoteCount(matched.size());
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recordId", recordId);
        result.put("weakTopics", weakTopics);
        result.put("totalWeakTopics", weakTopics.size());
        result.put("hasMatchedNotes",
                weakTopics.stream().anyMatch(w -> w.getMatchedNoteCount() > 0));

        log.info("薄弱点知识库匹配完成: recordId={}, weakTopics={}, matched={}",
                recordId, weakTopics.size(),
                weakTopics.stream().filter(w -> w.getMatchedNoteCount() > 0).count());

        return result;
    }

    // ==================== 10. 保存反馈到知识库 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public KnowledgeVO saveFeedbackToKnowledge(Long userId, Long recordId, Long questionId) {
        InterviewRecord record = getRecordWithCheck(recordId, userId);
        InterviewQuestion question = getQuestionWithCheck(questionId, recordId);

        if (question.getFeedback() == null && question.getSupplement() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该题暂无 AI 反馈可保存");
        }

        // 构建笔记内容
        StringBuilder content = new StringBuilder();
        content.append("# ").append(record.getPosition()).append(" 面试题\n\n");
        content.append("## 原题\n\n").append(question.getQuestion()).append("\n\n");

        if (question.getUserAnswer() != null) {
            content.append("## 你的回答\n\n").append(question.getUserAnswer()).append("\n\n");
        }

        if (question.getFeedback() != null) {
            content.append("## AI 点评\n\n").append(question.getFeedback()).append("\n\n");
        }

        if (question.getSupplement() != null) {
            content.append("## 补充知识点\n\n").append(question.getSupplement()).append("\n\n");
        }

        if (question.getFollowUpQuestion() != null
                && !"null".equals(question.getFollowUpQuestion())) {
            content.append("## 追问\n\n").append(question.getFollowUpQuestion()).append("\n\n");
            if (question.getFollowUpFeedback() != null) {
                content.append("## 追问点评\n\n").append(question.getFollowUpFeedback()).append("\n\n");
            }
        }

        // 生成标题
        String title = record.getPosition() + " 面试 — "
                + (question.getQuestion().length() > 30
                        ? question.getQuestion().substring(0, 30) + "..."
                        : question.getQuestion());

        KnowledgeEntry entry = new KnowledgeEntry();
        entry.setUserId(userId);
        entry.setTitle(title);
        entry.setContent(content.toString());
        entry.setCategory("INTERVIEW_NOTE");
        entry.setTags("面试反馈,AI点评," + record.getPosition());
        entry.setIsPublic(0);
        entry.setViewCount(0);

        knowledgeEntryMapper.insert(entry);
        log.info("面试反馈已保存到知识库: entryId={}, recordId={}, questionId={}",
                entry.getId(), recordId, questionId);

        KnowledgeVO vo = new KnowledgeVO();
        vo.setId(entry.getId());
        vo.setUserId(entry.getUserId());
        vo.setTitle(entry.getTitle());
        vo.setContent(entry.getContent());
        vo.setCategory(entry.getCategory());
        vo.setCategoryName(KnowledgeVO.categoryToName(entry.getCategory()));
        vo.setTags(entry.getTags());
        vo.setIsPublic(entry.getIsPublic());
        vo.setViewCount(entry.getViewCount());
        vo.setCreatedAt(entry.getCreatedAt());
        vo.setUpdatedAt(entry.getUpdatedAt());

        return vo;
    }

    // ==================== 幂等锁（防重复提交） ====================

    /**
     * 获取幂等锁 —— SETNX 原子抢占。
     * key = idempotent:submit:{userId}:{recordId}：同一面试记录同时只允许一个 AI 操作
     * （连点提交答案/结束面试 → 第二次被拒，不重复计费；与状态机 CAS 互不干扰）。
     * 抢锁失败 → 抛"请勿重复提交"；Redis 异常 → fail-open 放行（与限流一致：
     * 宁可多调一次 AI 也不阻断主流程）。
     */
    private void tryAcquireSubmitLock(Long userId, Long recordId) {
        String key = IDEMPOTENT_KEY_PREFIX + userId + ":" + recordId;
        try {
            Boolean locked = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", IDEMPOTENT_LOCK_TTL);
            if (!Boolean.TRUE.equals(locked)) {
                log.warn("重复提交被拦截: userId={}, recordId={}", userId, recordId);
                throw new BusinessException(ResultCode.REQUEST_IN_PROGRESS);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("幂等锁 Redis 异常，放行请求: userId={}, recordId={}", userId, recordId, e);
        }
    }

    /** 释放幂等锁（正常/异常路径都在 finally 调用；释放失败靠 TTL 兜底） */
    private void releaseSubmitLock(Long userId, Long recordId) {
        try {
            redisTemplate.delete(IDEMPOTENT_KEY_PREFIX + userId + ":" + recordId);
        } catch (Exception e) {
            log.warn("幂等锁释放失败，依赖 TTL 兜底: userId={}, recordId={}", userId, recordId, e);
        }
    }

    // ==================== 私有工具方法 ====================

    /**
     * 查询面试记录并校验所属权
     */
    private InterviewRecord getRecordWithCheck(Long recordId, Long userId) {
        InterviewRecord record = recordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(ResultCode.INTERVIEW_NOT_FOUND);
        }
        if (!record.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.INTERVIEW_NOT_BELONG);
        }
        return record;
    }

    /**
     * 查询题目并校验所属记录
     */
    private InterviewQuestion getQuestionWithCheck(Long questionId, Long recordId) {
        InterviewQuestion question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }
        if (!question.getRecordId().equals(recordId)) {
            throw new BusinessException(ResultCode.QUESTION_NOT_FOUND);
        }
        return question;
    }

    /**
     * 构建 Q&A JSON 数组（用于 AI 分析薄弱点）
     */
    private JSONArray buildQuestionsJson(List<InterviewQuestion> questions) {
        JSONArray arr = new JSONArray();
        for (InterviewQuestion q : questions) {
            JSONObject item = new JSONObject();
            item.set("question", q.getQuestion());
            item.set("type", q.getQuestionType());
            item.set("answer", q.getUserAnswer() != null ? q.getUserAnswer() : "未作答");
            item.set("score", q.getScore());
            item.set("feedback", q.getFeedback());
            arr.add(item);
        }
        return arr;
    }

    /**
     * 解析薄弱点 JSON 数组 → List<WeakTopicResponse>
     */
    private List<WeakTopicResponse> parseWeakTopics(JSONArray jsonArray) {
        List<WeakTopicResponse> result = new ArrayList<>();
        for (int i = 0; i < jsonArray.size(); i++) {
            JSONObject obj = jsonArray.getJSONObject(i);
            result.add(WeakTopicResponse.builder()
                    .topic(obj.getStr("topic"))
                    .weaknessLevel(obj.getStr("weaknessLevel"))
                    .suggestion(obj.getStr("suggestion"))
                    .matchedNoteCount(0)
                    .matchedNotes(new ArrayList<>())
                    .build());
        }
        return result;
    }

    /**
     * 解析薄弱点缓存 JSON 字符串 → List<WeakTopicResponse>
     */
    private List<WeakTopicResponse> parseWeakTopics(String json) {
        try {
            JSONArray arr = JSONUtil.parseArray(json);
            return parseWeakTopics(arr);
        } catch (Exception e) {
            log.error("解析薄弱点缓存失败: {}", json, e);
            return new ArrayList<>();
        }
    }
}
