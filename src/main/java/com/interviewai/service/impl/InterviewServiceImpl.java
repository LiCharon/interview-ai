package com.interviewai.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.interviewai.common.BusinessException;
import com.interviewai.common.JdSource;
import com.interviewai.common.PageResult;
import com.interviewai.common.ResultCode;
import com.interviewai.common.ScoreProfile;
import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AnswerResultResponse;
import com.interviewai.dto.response.FollowUpResultResponse;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.dto.response.WeakTopicResponse;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.entity.KnowledgeEntry;
import com.interviewai.entity.QuestionBank;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.mapper.KnowledgeEntryMapper;
import com.interviewai.mapper.QuestionBankMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.HybridSearchService;
import com.interviewai.service.InterviewService;
import com.interviewai.service.ScoreProfileRegistry;
import com.interviewai.vo.InterviewDetailVO;
import com.interviewai.vo.KnowledgeVO;
import com.interviewai.vo.QuestionBankItemVO;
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
import java.util.Collections;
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
    private QuestionBankMapper questionBankMapper;

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    /** 编程式事务：只包"数据库写"阶段（毫秒级），AI 调用在事务外，避免长占连接池 */
    @Resource
    private TransactionTemplate transactionTemplate;

    /** 幂等锁 key 前缀：idempotent:submit:{userId}:{recordId}（同一面试记录同时只允许一个 AI 操作） */
    private static final String IDEMPOTENT_KEY_PREFIX = "idempotent:submit:";

    /** 幂等锁 TTL：崩溃兜底（正常路径 finally 释放，不依赖 TTL） */
    private static final Duration IDEMPOTENT_LOCK_TTL = Duration.ofSeconds(60);

    /**
     * 评分档位注册表：无状态，直接在类内持有，避免给单测增加 mock 负担。
     */
    private final ScoreProfileRegistry scoreProfileRegistry = new ScoreProfileRegistry();

    /** 当前出题与评分提示词版本，写入 interview_record.prompt_version */
    private static final String PROMPT_VERSION = "2";

    private static final List<ScoreProfile.Dimension> STANDARD_SCORE_DIMENSIONS = List.of(
            new ScoreProfile.Dimension("correctness", "正确性", 40, null),
            new ScoreProfile.Dimension("depth", "深度", 30, null),
            new ScoreProfile.Dimension("expression", "表达", 30, null));

    private static final List<ScoreProfile.Dimension> AGENT_BEHAVIOR_DIMENSIONS = List.of(
            new ScoreProfile.Dimension("structure", "结构", 40, null),
            new ScoreProfile.Dimension("specificity", "具体性", 30, null),
            new ScoreProfile.Dimension("reflection", "反思", 30, null));

    // ==================== 1. 开始面试 ====================

    @Override
    public InterviewStartResponse startInterview(Long userId, InterviewStartRequest request) {
        // Step 1: 调 AI 生成题目（事务外：AI 最长 60s，不能占数据库连接；AI 失败不产生任何记录）
        String bankDigest = buildBankDigest(request.getPositionCode());
        String requestedTopic = request.getPracticeTopic();
        String practiceTopic = requestedTopic == null || requestedTopic.isBlank() ? null : requestedTopic.strip();
        JSONArray aiQuestions = aiService.generateQuestions(
                request.getPosition(),
                request.getCompany(),
                request.getDifficulty(),
                request.getJobType(),
                request.getQuestionCount(),
                request.getFocusAreas(),
                request.getJdContent(),
                request.getResumeContent(),
                request.getPositionCode(),
                bankDigest,
                practiceTopic
        );

        // Step 2-3: 建记录 + 逐条插题（事务内，毫秒级，要么全成要么全没）
        // 注：AI 调用移出事务后，若落库失败会浪费一次 AI 调用（AI 无法回滚，可接受）
        InterviewStartResponse response = transactionTemplate.execute(status -> {
            // Step 2: 创建面试记录
            InterviewRecord record = new InterviewRecord();
            record.setUserId(userId);
            record.setPosition(request.getPosition());
            record.setPositionCode(request.getPositionCode());
            record.setCompany(request.getCompany());
            record.setDifficulty(request.getDifficulty());
            record.setJobType(request.getJobType());
            record.setFocusAreas(request.getFocusAreas() != null
                    ? String.join(",", request.getFocusAreas()) : null);
            record.setJdContent(request.getJdContent());
            // JD 来源：带生成标识的记为 GENERATED，其余视为学生提供的真实 JD
            boolean generatedJd = request.getJdContent() != null
                    && request.getJdContent().contains(JdSource.MARK);
            record.setJdSource(generatedJd ? JdSource.GENERATED : JdSource.REAL);
            record.setJdConfirmed(Boolean.TRUE.equals(request.getJdConfirmed()) || !generatedJd ? 1 : 0);
            record.setResumeContent(request.getResumeContent());
            record.setQuestionCount(aiQuestions.size());
            record.setStatus("IN_PROGRESS");
            record.setStartedAt(LocalDateTime.now());

            recordMapper.insert(record);

            // Step 3: 逐条存入面试题目
            List<InterviewStartResponse.QuestionItem> questionItems = new ArrayList<>();
            JSONArray profileSnapshot = new JSONArray();

            for (int i = 0; i < aiQuestions.size(); i++) {
                JSONObject aiQ = aiQuestions.getJSONObject(i);

                InterviewQuestion question = new InterviewQuestion();
                question.setRecordId(record.getId());
                question.setQuestion(aiQ.getStr("question"));
                question.setQuestionType(aiQ.getStr("type"));
                // 知识点用于评分时匹配公共题库资料；模型未返回时留空，回落按岗位取资料
                question.setKnowledgePoint(aiQ.getStr("knowledgePoint"));
                // expectedPoints 存为 JSON 字符串，评分时才用，不返回给用户
                question.setExpectedPoints(JSONUtil.toJsonStr(aiQ.getJSONArray("expectedPoints")));
                question.setQuestionOrder(i + 1);
                // 生成题的依据来源记为模型通识；接题库后由题目自身来源覆盖
                question.setSource("MODEL_COMMON");

                // 岗位×题型评分档位：出题时定档，整场按此口径评分
                ScoreProfile scoreProfile = scoreProfileRegistry.resolve(
                        record.getPositionCode(), question.getQuestionType());
                if (scoreProfile != null) {
                    question.setScoreProfile(scoreProfile.getCode());
                }

                questionMapper.insert(question);

                JSONObject profileItem = new JSONObject();
                profileItem.put("order", i + 1);
                profileItem.put("questionType", question.getQuestionType());
                profileItem.put("scoreProfile", question.getScoreProfile());
                profileSnapshot.add(profileItem);

                // 构建返回给前端的题目项（不含 expectedPoints）
                questionItems.add(InterviewStartResponse.QuestionItem.builder()
                        .questionId(question.getId())
                        .order(i + 1)
                        .question(question.getQuestion())
                        .type(question.getQuestionType())
                        .build());
            }

            // 考察与评价依据快照：维护者之后改题库或调权重，旧记录仍按当时口径回看
            JSONObject snapshot = new JSONObject();
            snapshot.put("positionCode", record.getPositionCode());
            snapshot.put("position", record.getPosition());
            snapshot.put("promptVersion", PROMPT_VERSION);
            snapshot.put("questions", profileSnapshot);
            if (practiceTopic != null) {
                snapshot.set("practiceTopic", practiceTopic);
            }
            record.setPromptVersion(PROMPT_VERSION);
            record.setExamProfileSnapshot(snapshot.toString());
            recordMapper.updateById(record);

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

            // Step 3: 调 AI 评分（按出题时定下的岗位×题型档位）
            ScoreProfile profile = resolveProfile(record, question);
            String referenceDigest = resolveReferenceDigest(record, question);
            JSONObject scoreResult = aiService.scoreAnswer(
                    question.getQuestion(),
                    question.getExpectedPoints(),
                    answer,
                    profile,
                    referenceDigest
            );

            // Step 4: 更新题目
            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setUserAnswer(answer);
            question.setScore(totalScore);
            question.setScoreBreakdown(writeScoreWithReference(scoreResult, referenceDigest));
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
                    .referenceBasis(scoreResult.getStr("referenceBasis"))
                    .dimensions(buildDimensions(profile, scoreResult))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 2.5 流式提交回答（SSE） ====================

    @Override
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

            // Step 2: 流式 AI 评分（按出题时定下的岗位×题型档位）
            ScoreProfile profile = resolveProfile(record, question);
            String referenceDigest = resolveReferenceDigest(record, question);
            JSONObject scoreResult = aiService.scoreAnswerStream(
                    question.getQuestion(),
                    question.getExpectedPoints(),
                    answer,
                    onChunk,
                    profile,
                    referenceDigest);

            // Step 3: 更新题目
            BigDecimal totalScore = new BigDecimal(scoreResult.getInt("totalScore"));
            question.setUserAnswer(answer);
            question.setScore(totalScore);
            question.setScoreBreakdown(writeScoreWithReference(scoreResult, referenceDigest));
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
                    .referenceBasis(scoreResult.getStr("referenceBasis"))
                    .dimensions(buildDimensions(profile, scoreResult))
                    .build();
        } finally {
            releaseSubmitLock(userId, recordId);
        }
    }

    // ==================== 3. 结束面试 ====================

    @Override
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
                item.put("order", q.getQuestionOrder());
                item.put("question", q.getQuestion());
                item.put("type", q.getQuestionType());
                item.put("knowledgePoint", q.getKnowledgePoint());
                item.put("source", q.getSource());
                item.put("scoreProfile", q.getScoreProfile());
                item.put("answer", q.getUserAnswer() != null ? q.getUserAnswer() : "未作答");
                item.put("score", q.getScore());
                item.put("feedback", q.getFeedback());
                item.put("referenceBasis", extractReferenceBasis(q.getScoreBreakdown()));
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
            record.setAvgScore(answeredCount > 0
                    ? totalScore.divide(new BigDecimal(answeredCount), 2, BigDecimal.ROUND_HALF_UP)
                    : BigDecimal.ZERO);
            record.setStatus("COMPLETED");
            record.setFinishedAt(LocalDateTime.now());

            recordMapper.updateById(record);
            log.info("面试结束，报告生成完成: recordId={}, avgScore={}", recordId, record.getAvgScore());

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
                item.put("order", q.getQuestionOrder());
                item.put("question", q.getQuestion());
                item.put("type", q.getQuestionType());
                item.put("knowledgePoint", q.getKnowledgePoint());
                item.put("source", q.getSource());
                item.put("scoreProfile", q.getScoreProfile());
                item.put("answer", q.getUserAnswer() != null ? q.getUserAnswer() : "未作答");
                item.put("score", q.getScore());
                item.put("feedback", q.getFeedback());
                item.put("referenceBasis", extractReferenceBasis(q.getScoreBreakdown()));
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
            record.setAvgScore(avgScore);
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
                        .source(q.getSource())
                        .knowledgePoint(q.getKnowledgePoint())
                        .scoreProfile(q.getScoreProfile())
                        .referenceBasis(extractReferenceBasis(q.getScoreBreakdown()))
                        .referenceDigest(readScoreText(q.getScoreBreakdown(), "referenceDigest"))
                        .dimensions(readReportDimensions(record, q))
                        .userAnswer(q.getUserAnswer())
                        .score(q.getScore())
                        .feedback(q.getFeedback())
                        .supplement(q.getSupplement())
                        .followUpQuestion(q.getFollowUpQuestion())
                        .followUps(readDetailFollowUps(q))
                        .build())
                .collect(Collectors.toList());

        return InterviewDetailVO.builder()
                .recordId(record.getId())
                .position(record.getPosition())
                .positionCode(record.getPositionCode())
                .practiceTopic(readPracticeTopic(record.getExamProfileSnapshot()))
                .mode(record.getMode())
                .jdSource(record.getJdSource())
                .promptVersion(record.getPromptVersion())
                .company(record.getCompany())
                .difficulty(record.getDifficulty())
                .jobType(record.getJobType())
                .questionCount(record.getQuestionCount())
                .answeredCount(answeredCount)
                .avgScore(record.getAvgScore())
                .status(record.getStatus())
                .report(record.getReport())
                .startedAt(record.getStartedAt())
                .finishedAt(record.getFinishedAt())
                .questions(questionVOs)
                .build();
    }

    private String readDetailFollowUps(InterviewQuestion question) {
        if (question.getFollowUps() != null && !question.getFollowUps().isBlank()) {
            return question.getFollowUps();
        }
        if (question.getFollowUpAnswer() == null) {
            return null;
        }
        JSONObject followUp = new JSONObject();
        followUp.set("question", question.getFollowUpQuestion());
        followUp.set("answer", question.getFollowUpAnswer());
        followUp.set("score", question.getFollowUpScore());
        followUp.set("feedback", question.getFollowUpFeedback());
        JSONArray list = new JSONArray();
        list.add(followUp);
        return list.toString();
    }

    private List<InterviewDetailVO.ReportDimensionScore> readReportDimensions(InterviewRecord record,
                                                                             InterviewQuestion question) {
        String savedScores = question.getScoreBreakdown();
        if (savedScores == null || savedScores.isBlank()) {
            return Collections.emptyList();
        }
        JSONObject breakdown;
        try {
            breakdown = JSONUtil.parseObj(savedScores);
        } catch (RuntimeException e) {
            return Collections.emptyList();
        }
        ScoreProfile savedProfile = scoreProfileRegistry.byCode(question.getScoreProfile());
        List<ScoreProfile.Dimension> definitions = STANDARD_SCORE_DIMENSIONS;
        if (savedProfile != null) {
            definitions = savedProfile.getDimensions();
        } else if ("AGENT".equals(record.getMode()) && "BEHAVIOR".equals(question.getQuestionType())) {
            definitions = AGENT_BEHAVIOR_DIMENSIONS;
        }
        List<InterviewDetailVO.ReportDimensionScore> dimensions = new ArrayList<>();
        for (ScoreProfile.Dimension definition : definitions) {
            BigDecimal score = breakdown.getBigDecimal(definition.getKey());
            if (score != null) {
                dimensions.add(InterviewDetailVO.ReportDimensionScore.builder()
                        .key(definition.getKey())
                        .label(definition.getLabel())
                        .score(score)
                        .max(definition.getMax())
                        .build());
            }
        }
        return dimensions;
    }

    private String readPracticeTopic(String snapshot) {
        if (snapshot == null || snapshot.isBlank()) {
            return null;
        }
        try {
            return JSONUtil.parseObj(snapshot).getStr("practiceTopic");
        } catch (RuntimeException e) {
            log.warn("无法解析面试考察快照，跳过专项主题");
            return null;
        }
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
                    answer,
                    resolveReferenceDigest(record, question));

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
                    onChunk,
                    resolveReferenceDigest(record, question));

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

    // ==================== 评分档位 ====================

    /**
     * 取本题的评分档位：优先用题目上记录的 score_profile（出题时定档），
     * 旧数据没有记录时按岗位+题型现算，再没有就返回 null 走原有三维。
     */
    private ScoreProfile resolveProfile(InterviewRecord record, InterviewQuestion question) {
        ScoreProfile byCode = scoreProfileRegistry.byCode(question.getScoreProfile());
        if (byCode != null) {
            return byCode;
        }
        return scoreProfileRegistry.resolve(record.getPositionCode(), question.getQuestionType());
    }

    /**
     * 把模型返回的维度分拼成前端可直接渲染的结构。
     * 模型漏字段时补 0，不抛异常——单题维度缺失不该让整场面试失败。
     */
    private List<AnswerResultResponse.DimensionScore> buildDimensions(ScoreProfile profile, JSONObject scoreResult) {
        if (profile == null) {
            return null;
        }
        List<AnswerResultResponse.DimensionScore> dimensions = new ArrayList<>();
        for (ScoreProfile.Dimension dim : profile.getDimensions()) {
            Integer score = scoreResult.getInt(dim.getKey());
            dimensions.add(AnswerResultResponse.DimensionScore.builder()
                    .key(dim.getKey())
                    .label(dim.getLabel())
                    .score(score == null ? 0 : score)
                    .max(dim.getMax())
                    .build());
        }
        return dimensions;
    }

    /**
     * 取该岗位已发布题目的摘要，注入出题提示词，让生成的题与公共题库保持同一套考点。
     * 题库读取失败按「不注入」处理，不能因为参考素材缺失就阻断创建面试。
     */
    private String buildBankDigest(String positionCode) {
        if (positionCode == null || positionCode.trim().isEmpty()) {
            return null;
        }
        List<QuestionBankItemVO> items;
        try {
            items = questionBankMapper.selectPublishedByPosition(positionCode.trim(), null, 12);
        } catch (Exception e) {
            log.warn("读取岗位题库失败，本次出题不注入题库参考: positionCode={}", positionCode, e);
            return null;
        }
        if (items == null || items.isEmpty()) {
            return null;
        }

        StringBuilder sb = new StringBuilder();
        for (QuestionBankItemVO item : items) {
            sb.append("- [").append(item.getQuestionType())
                    .append("/").append(item.getDifficulty()).append("] ")
                    .append(item.getQuestion());
            if (item.getKnowledgePoint() != null && !item.getKnowledgePoint().isEmpty()) {
                sb.append("（知识点：").append(item.getKnowledgePoint()).append("）");
            }
            if (item.getFollowUpDirection() != null && !item.getFollowUpDirection().isEmpty()) {
                sb.append("；").append(item.getFollowUpDirection());
            }
            if (item.getScoringPoints() != null && !item.getScoringPoints().isEmpty()) {
                sb.append("；评分要点：").append(item.getScoringPoints());
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    /**
     * 取本题评分可用的公共资料摘要：优先题库原题，其次同知识点，再回落同岗位同题型。
     * 读取失败按「不注入」处理——资料缺失不能阻断评分。
     */
    private String resolveReferenceDigest(InterviewRecord record, InterviewQuestion question) {
        List<String> collected = new ArrayList<>();
        try {
            if (question.getBankId() != null) {
                QuestionBank bank = questionBankMapper.selectById(question.getBankId());
                if (bank != null && "PUBLISHED".equals(bank.getStatus())
                        && bank.getReferenceMaterial() != null
                        && !bank.getReferenceMaterial().trim().isEmpty()) {
                    collected.add(bank.getReferenceMaterial().trim());
                }
            }
            if (collected.isEmpty() && question.getKnowledgePoint() != null
                    && !question.getKnowledgePoint().trim().isEmpty()) {
                collected = questionBankMapper.selectReferenceByKnowledgePoint(
                        question.getKnowledgePoint().trim(), 3);
            }
            if ((collected == null || collected.isEmpty())
                    && record.getPositionCode() != null && !record.getPositionCode().trim().isEmpty()
                    && question.getQuestionType() != null && !question.getQuestionType().trim().isEmpty()) {
                collected = questionBankMapper.selectReferenceByPositionType(
                        record.getPositionCode().trim(), question.getQuestionType().trim(), 4);
            }
            if (collected == null || collected.isEmpty()) {
                if (record.getPositionCode() != null && !record.getPositionCode().trim().isEmpty()) {
                    collected = questionBankMapper.selectReferenceByPosition(
                            record.getPositionCode().trim(), 4);
                }
            }
        } catch (Exception e) {
            log.warn("读取评分参考资料失败，本次不注入: recordId={}, questionId={}",
                    record.getId(), question.getId(), e);
            return null;
        }
        if (collected == null || collected.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        int index = 1;
        for (String material : collected) {
            if (material == null || material.trim().isEmpty() || sb.indexOf(material.trim()) >= 0) {
                continue;
            }
            sb.append("资料").append(index++).append("：").append(material.trim()).append("\n");
        }
        if (sb.length() == 0) {
            return null;
        }
        String digest = sb.toString().trim();
        return digest.length() > 1200 ? digest.substring(0, 1200) + "…" : digest;
    }

    /**
     * 从评分明细中取「依据哪条资料」的标注，供报告引用；缺失时返回 null。
     */
    private String extractReferenceBasis(String scoreBreakdown) {
        return readScoreText(scoreBreakdown, "referenceBasis");
    }

    private String readScoreText(String scoreBreakdown, String field) {
        if (scoreBreakdown == null || scoreBreakdown.isBlank()) {
            return null;
        }
        try {
            String value = JSONUtil.parseObj(scoreBreakdown).getStr(field);
            return value == null || value.isBlank() ? null : value.strip();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String writeScoreWithReference(JSONObject scoreResult, String referenceDigest) {
        if (referenceDigest == null) {
            scoreResult.remove("referenceDigest");
        } else {
            scoreResult.set("referenceDigest", referenceDigest);
        }
        return JSONUtil.toJsonStr(scoreResult);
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
