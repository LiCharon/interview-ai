package com.interviewai.service;

import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AnswerResultResponse;
import com.interviewai.dto.response.FollowUpResultResponse;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.dto.response.WeakTopicResponse;
import com.interviewai.vo.InterviewDetailVO;
import com.interviewai.vo.KnowledgeVO;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 面试服务接口
 */
public interface InterviewService {

    /**
     * 开始面试 — AI 出题
     */
    InterviewStartResponse startInterview(Long userId, InterviewStartRequest request);

    /**
     * 提交回答 — AI 评分
     */
    AnswerResultResponse submitAnswer(Long userId, Long recordId, Long questionId, String answer);

    /**
     * 流式提交回答 — AI 边评分边推送（SSE）
     */
    AnswerResultResponse submitAnswerStream(Long userId, Long recordId, Long questionId,
                                            String answer, Consumer<String> onChunk);

    /**
     * 结束面试 — AI 生成报告
     */
    String finishInterview(Long userId, Long recordId);

    /**
     * 流式结束面试 — 边生成报告边推送（SSE）
     */
    String finishInterviewStream(Long userId, Long recordId, Consumer<String> onChunk);

    /**
     * 获取面试详情（含全部题目和回答）
     */
    InterviewDetailVO getInterviewDetail(Long userId, Long recordId);

    /**
     * 分页查询面试历史
     */
    Object getHistory(Long userId, int page, int size);

    /**
     * 删除面试记录
     */
    void deleteInterview(Long userId, Long recordId);

    // ==================== 面试↔知识库联动 ====================

    /**
     * 提交追问回答 — AI 评分
     */
    FollowUpResultResponse submitFollowUp(Long userId, Long recordId, Long questionId, String answer);

    /**
     * 流式提交追问 — AI 边评分边推送（SSE）
     */
    FollowUpResultResponse submitFollowUpStream(Long userId, Long recordId, Long questionId,
                                                String answer, Consumer<String> onChunk);

    /**
     * 分析薄弱知识点 — AI 基于全部作答识别薄弱领域
     */
    List<WeakTopicResponse> getWeakTopics(Long userId, Long recordId);

    /**
     * 薄弱点匹配知识库 — 在用户知识库中搜索与薄弱点相关的笔记
     */
    Map<String, Object> matchKnowledgeNotes(Long userId, Long recordId);

    /**
     * 将AI反馈保存为知识库笔记 — 面试中的知识点沉淀到知识库
     */
    KnowledgeVO saveFeedbackToKnowledge(Long userId, Long recordId, Long questionId);
}
