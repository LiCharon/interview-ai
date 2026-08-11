package com.interviewai.service.impl;

import com.interviewai.dto.request.InterviewStartRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * C 批事务边界防回归测试
 * <p>
 * 锁定的契约：**AI 调用（外部 HTTP，单次最长 60s）不得包在数据库事务里**——
 * 事务 = 数据库连接的生命周期，长事务会把连接池占满，其他请求全排队。
 * 修复前这些方法带 @Transactional → 断言红；修复后无注解 → 绿。
 * 未来有人把注解加回去（图省事）→ 立刻红。
 * <p>
 * 测试边界（如实记录）：Mockito 单测中 @Transactional 本就不产生代理，
 * 这里断言的是"契约"（注解层面），连接占用的真实改善靠代码审查 + 人工验收。
 */
@DisplayName("C 批事务边界：AI 调用不得包在事务里")
class InterviewServiceTxBoundaryTest {

    @Test
    @DisplayName("C1: startInterview 无事务（AI 生成题目在事务外）")
    void startInterviewAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "startInterview", Long.class, InterviewStartRequest.class));
    }

    @Test
    @DisplayName("C1: submitAnswer 无事务（AI 评分在事务外）")
    void submitAnswerAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "submitAnswer", Long.class, Long.class, Long.class, String.class));
    }

    @Test
    @DisplayName("C1: submitFollowUp 无事务（AI 追问评分在事务外）")
    void submitFollowUpAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "submitFollowUp", Long.class, Long.class, Long.class, String.class));
    }

    @Test
    @DisplayName("C2: submitAnswerStream 无事务（流式 AI 评分在事务外）")
    void submitAnswerStreamAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "submitAnswerStream", Long.class, Long.class, Long.class, String.class, Consumer.class));
    }

    @Test
    @DisplayName("C2: finishInterview 无事务（AI 生成报告在事务外）")
    void finishInterviewAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "finishInterview", Long.class, Long.class));
    }

    @Test
    @DisplayName("C2: finishInterviewStream 无事务（流式生成报告在事务外）")
    void finishInterviewStreamAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "finishInterviewStream", Long.class, Long.class, Consumer.class));
    }

    @Test
    @DisplayName("C2: submitFollowUpStream 无事务（流式追问评分在事务外）")
    void submitFollowUpStreamAiCallOutsideTx() throws NoSuchMethodException {
        assertNoTransactional(InterviewServiceImpl.class.getDeclaredMethod(
                "submitFollowUpStream", Long.class, Long.class, Long.class, String.class, Consumer.class));
    }

    private void assertNoTransactional(Method method) {
        assertNull(method.getAnnotation(Transactional.class),
                method.getName() + " 不得带 @Transactional：AI 调用期间会长时间占用数据库连接（连接池耗尽全站排队）");
    }
}
