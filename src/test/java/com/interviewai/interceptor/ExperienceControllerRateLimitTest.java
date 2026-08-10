package com.interviewai.interceptor;

import com.interviewai.annotation.RateLimit;
import com.interviewai.controller.ExperienceController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 验证面经 AI 搜索端点的 @RateLimit 限流配置
 * 业务后果：search 免登录调 AI（花钱），无限流可被脚本无限刷
 */
@DisplayName("ExperienceController 限流注解验证")
class ExperienceControllerRateLimitTest {

    @Test
    @DisplayName("search 端点必须有 @RateLimit（防未登录刷 AI）")
    void searchShouldHaveRateLimit() throws NoSuchMethodException {
        Method method = ExperienceController.class.getMethod("search", String.class);
        RateLimit annotation = method.getAnnotation(RateLimit.class);
        assertNotNull(annotation, "search 缺少 @RateLimit 注解（免登录调 AI，必须限流）");
        assertEquals("experience_search", annotation.key());
        assertEquals(30, annotation.count(), "AI 搜索应限制为每天 30 次（与 knowledge_search 一致）");
        assertEquals(TimeUnit.DAYS, annotation.timeUnit());
    }
}
