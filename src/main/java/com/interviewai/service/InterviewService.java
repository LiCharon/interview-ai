package com.interviewai.service;

import com.interviewai.dto.request.InterviewStartRequest;
import com.interviewai.dto.response.AnswerResultResponse;
import com.interviewai.dto.response.InterviewStartResponse;
import com.interviewai.vo.InterviewDetailVO;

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
}
