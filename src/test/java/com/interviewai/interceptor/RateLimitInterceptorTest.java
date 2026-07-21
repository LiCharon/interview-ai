package com.interviewai.interceptor;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.method.HandlerMethod;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * RateLimitInterceptor 单元测试 — 限流安全边界
 * <p>
 * 限流是防滥用防线。放行不该放的请求 = 恶意用户可以打垮 AI API 额度；
 * 拦截不该拦截的请求 = 正常用户被锁死。
 * 每个测试编码一个"方向错误"的业务后果。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("RateLimitInterceptor")
class RateLimitInterceptorTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private RateLimitInterceptor interceptor;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    // ==================== 放行场景 ====================

    @Nested
    @DisplayName("放行 — 不触发限流")
    class PassThrough {

        @Test
        @DisplayName("非 HandlerMethod 放行：静态资源/OPTIONS 请求 handler 不是 HandlerMethod，"
                + "拦截会导致资源请求被错误校验，页面白屏")
        void passesThroughForNonHandlerMethod() {
            assertThat(interceptor.preHandle(request, response, "not a handler"))
                    .isTrue();
            verifyNoInteractions(redisTemplate);
        }

        @Test
        @DisplayName("无 @RateLimit 注解放行：未标注的方法没有限流意图，"
                + "拦截会阻止正常 API 调用，用户被误拦")
        void passesThroughWhenNoAnnotation() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("unannotatedMethod");

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
            verifyNoInteractions(redisTemplate);
        }

        @Test
        @DisplayName("userId 为 null 降级为 IP 限流：未登录用户（如注册/登录接口）"
                + "通过客户端 IP 进行限流计数，防止暴力破解。"
                + "IP 来自 getRemoteAddr，Redis Key 前缀为 ip:")
        void fallsBackToIpWhenUserIdIsNull() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(null);
            when(request.getRemoteAddr()).thenReturn("192.168.1.100");
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(1L);

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();

            // 验证 Redis Key 使用 IP 而非 "null"
            verify(valueOperations).setIfAbsent(
                    contains("ip:192.168.1.100"),
                    eq(0), anyLong(), any(TimeUnit.class));
        }

        @Test
        @DisplayName("计数未超限放行：count <= limit 时正常放行，"
                + "拦截会导致用户在第 1 次请求就被拒绝")
        void passesThroughWhenCountUnderLimit() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(5L);

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
        }

        @Test
        @DisplayName("计数刚好等于阈值放行：count == limit 是合法的最后一次请求，"
                + "拦截 = 用户配额实际比声称的少 1")
        void passesThroughWhenCountEqualsLimit() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(10L);

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
        }
    }

    // ==================== 拒绝场景 ====================

    @Nested
    @DisplayName("拒绝 — 触发限流")
    class Reject {

        @Test
        @DisplayName("超限拒绝→BusinessException：21 次请求在限流窗口内，"
                + "第 21 次应被拒绝。放行会导致限流形同虚设，"
                + "AI API 可以被无限调用直至额度耗尽")
        void rejectsWhenCountExceedsLimit() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(11L); // > count=10

            assertThatThrownBy(() -> interceptor.preHandle(request, response, handler))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("操作过于频繁");
        }

        @Test
        @DisplayName("不同用户独立计数：userId=1 超限不妨碍 userId=2，"
                + "Redis Key 隔离失败会导致一个用户消耗所有人的配额")
        void isolatesCountsByUserId() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");

            // userId=1 超限
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.increment(anyString())).thenReturn(11L);

            assertThatThrownBy(() -> interceptor.preHandle(request, response, handler))
                    .isInstanceOf(BusinessException.class);

            // userId=2 应独立计数
            when(request.getAttribute("userId")).thenReturn(2L);
            when(valueOperations.increment(anyString())).thenReturn(1L);

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
        }
    }

    // ==================== 容错 ====================

    @Nested
    @DisplayName("容错 — Redis 不可用时 fail-open")
    class FailOpen {

        @Test
        @DisplayName("Redis 抛异常→放行：Redis 连接断开时不拦截请求，"
                + "fail-close 会导致 Redis 宕机 = 整个面试功能不可用。"
                + "宁可放行一个不被限流的请求，也不让 Redis 故障演变成全局 500")
        void failsOpenWhenRedisThrowsException() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenThrow(new RuntimeException("Connection refused"));

            // 不应抛异常，请求应被放行
            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
        }

        @Test
        @DisplayName("increment 返回 null→放行：极端情况下 Redis 客户端返回 null，"
                + "null > limit 比较会 NPE 崩掉整个请求。放行比崩溃更安全")
        void failsOpenWhenIncrementReturnsNull() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("annotatedMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(null);

            assertThat(interceptor.preHandle(request, response, handler))
                    .isTrue();
        }
    }

    // ==================== Redis Key 正确性 ====================

    @Nested
    @DisplayName("Redis Key — 确保隔离正确")
    class RedisKeyCorrectness {

        @Test
        @DisplayName("SETNX 使用注解配置的 TTL：time=2 + timeUnit=HOURS → "
                + "key 过期时间应为 2 小时。如果 TTL 配错，"
                + "用户可能被永久限流（无 TTL）或永远不被限流（TTL 太短）")
        void setsCorrectTtlFromAnnotation() throws NoSuchMethodException {
            HandlerMethod handler = mockMethod("hourlyLimitMethod");
            when(request.getAttribute("userId")).thenReturn(1L);
            when(valueOperations.setIfAbsent(anyString(), eq(0), anyLong(), any(TimeUnit.class)))
                    .thenReturn(true);
            when(valueOperations.increment(anyString())).thenReturn(1L);

            interceptor.preHandle(request, response, handler);

            verify(valueOperations).setIfAbsent(
                    contains("hourly_limit"),
                    eq(0),
                    eq(2L),
                    eq(TimeUnit.HOURS));
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 创建模拟的 HandlerMethod。
     * annotatedMethod: 有 @RateLimit(count=10, message="操作过于频繁...")
     * unannotatedMethod: 无注解
     * hourlyLimitMethod: @RateLimit(key="hourly_limit", count=5, time=2, timeUnit=HOURS)
     */
    private HandlerMethod mockMethod(String methodName) throws NoSuchMethodException {
        return new HandlerMethod(new TestController(), methodName);
    }

    /**
     * 内部测试用 Controller，提供不同注解的方法
     */
    static class TestController {

        @RateLimit(count = 10, message = "操作过于频繁，请稍后再试")
        public void annotatedMethod() {}

        public void unannotatedMethod() {}

        @RateLimit(key = "hourly_limit", count = 5, time = 2, timeUnit = TimeUnit.HOURS)
        public void hourlyLimitMethod() {}
    }
}
