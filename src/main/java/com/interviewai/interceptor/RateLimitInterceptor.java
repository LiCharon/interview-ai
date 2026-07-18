package com.interviewai.interceptor;

import com.interviewai.annotation.RateLimit;
import com.interviewai.common.BusinessException;
import com.interviewai.common.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.concurrent.TimeUnit;

/**
 * 接口限流拦截器 — 基于 Redis 滑动窗口简单实现
 *
 * 原理：以 "rate_limit:{key}:{userId}" 为 Redis Key，每次请求自增。
 * 首次请求时设置过期时间（即时间窗口），窗口内超过 count 次则拒绝。
 */
@Slf4j
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        HandlerMethod handlerMethod = (HandlerMethod) handler;
        RateLimit rateLimit = handlerMethod.getMethodAnnotation(RateLimit.class);

        // 方法上没有 @RateLimit 注解，直接放行
        if (rateLimit == null) {
            return true;
        }

        // 获取用户ID（由 JwtInterceptor 提前设置）
        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return true;
        }

        // 构建 Redis Key: rate_limit:{业务key}:{userId}
        String redisKey = "rate_limit:" + rateLimit.key() + ":" + userId;

        try {
            // 先原子性地创建 key 并设置过期时间（SET NX EX）
            // 即使后续 increment 前崩溃，key 也有 TTL，不会永久锁定用户
            redisTemplate.opsForValue()
                    .setIfAbsent(redisKey, 0, rateLimit.time(), rateLimit.timeUnit());

            // 自增计数
            Long count = redisTemplate.opsForValue().increment(redisKey);

            // 判断是否超限（count 为 null 时放行，fail-open）
            if (count != null && count > rateLimit.count()) {
                log.warn("接口限流触发: userId={}, key={}, count={}", userId, rateLimit.key(), count);
                throw new BusinessException(ResultCode.INTERVIEW_LIMIT_EXCEEDED, rateLimit.message());
            }
        } catch (BusinessException e) {
            throw e; // 限流异常透传
        } catch (Exception e) {
            // Redis 不可用时 fail-open：记录错误但放行请求
            log.error("限流 Redis 异常，放行请求: key={}, userId={}", rateLimit.key(), userId, e);
        }

        return true;
    }
}
