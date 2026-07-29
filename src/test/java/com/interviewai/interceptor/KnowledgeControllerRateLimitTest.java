package com.interviewai.interceptor;

import com.interviewai.annotation.RateLimit;
import com.interviewai.controller.KnowledgeController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 验证知识库搜索/评估/调试端点的 @RateLimit 限流配置
 */
@DisplayName("KnowledgeController 限流注解验证")
class KnowledgeControllerRateLimitTest {

    @Test
    @DisplayName("rag-search 端点应有 @RateLimit(30/DAY)")
    void ragSearchShouldHaveRateLimit() throws NoSuchMethodException {
        Method method = KnowledgeController.class.getMethod("ragSearch", Long.class, String.class, int.class);
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        assertNotNull(annotation, "ragSearch 缺少 @RateLimit 注解");
        assertEquals("knowledge_search", annotation.key());
        assertEquals(30, annotation.count());
        assertEquals(TimeUnit.DAYS, annotation.timeUnit());
    }

    @Test
    @DisplayName("rag-search/ai 端点应有 @RateLimit(30/DAY)")
    void ragSearchWithAiShouldHaveRateLimit() throws NoSuchMethodException {
        Method method = KnowledgeController.class.getMethod("ragSearchWithAi", Long.class, String.class, int.class);
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        assertNotNull(annotation, "ragSearchWithAi 缺少 @RateLimit 注解");
        assertEquals("knowledge_search", annotation.key());
        assertEquals(30, annotation.count());
    }

    @Test
    @DisplayName("hybrid-search 端点应有 @RateLimit(30/DAY)")
    void hybridSearchShouldHaveRateLimit() throws NoSuchMethodException {
        Method method = KnowledgeController.class.getMethod("hybridSearch", Long.class, String.class, int.class);
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        assertNotNull(annotation, "hybridSearch 缺少 @RateLimit 注解");
        assertEquals("knowledge_search", annotation.key());
        assertEquals(30, annotation.count());
    }

    @Test
    @DisplayName("eval-recall 端点应有 @RateLimit(10/DAY) — 评估接口应更严格")
    void evalRecallShouldHaveTighterRateLimit() throws NoSuchMethodException {
        Method method = KnowledgeController.class.getMethod("evalRecall", Long.class, String.class, int.class);
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        assertNotNull(annotation, "evalRecall 缺少 @RateLimit 注解");
        assertEquals(10, annotation.count(), "评估接口应限制为每天 10 次");
    }

    @Test
    @DisplayName("所有搜索/评估端点至少 count ≤ 30")
    void allRateLimitedEndpointsShouldHaveReasonableCounts() {
        for (Method method : KnowledgeController.class.getDeclaredMethods()) {
            RateLimit annotation = method.getAnnotation(RateLimit.class);
            if (annotation == null) continue;
            assertTrue(annotation.count() <= 30,
                    method.getName() + " 限流次数偏高: " + annotation.count()
                            + "/" + annotation.time() + " " + annotation.timeUnit());
        }
    }
}
