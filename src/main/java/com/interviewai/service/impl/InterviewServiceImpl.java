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
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.entity.InterviewQuestion;
import com.interviewai.entity.InterviewRecord;
import com.interviewai.mapper.InterviewQuestionMapper;
import com.interviewai.mapper.InterviewRecordMapper;
import com.interviewai.service.AiService;
import com.interviewai.service.InterviewService;
import com.interviewai.vo.InterviewDetailVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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

    // ==================== 1. 开始面试 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InterviewStartResponse startInterview(Long userId, InterviewStartRequest request) {
        // Step 1: 调 AI 生成题目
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
        log.info("面试记录创建成功: recordId={}, questionCount={}", record.getId(), aiQuestions.size());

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
    }

    // ==================== 2. 提交回答 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AnswerResultResponse submitAnswer(Long userId, Long recordId, Long questionId, String answer) {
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
    }

    // ==================== 3. 结束面试 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String finishInterview(Long userId, Long recordId) {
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
}
