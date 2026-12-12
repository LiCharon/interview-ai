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

        // 构建 Redis Key 标识：已登录用户用 userId，未登录（如注册/登录接口）降级为 IP
        Long userId = (Long) request.getAttribute("userId");
        String identity;
        if (userId != null) {
            identity = "u:" + userId;
        } else {
            identity = "ip:" + getClientIp(request);
        }

        checkRateLimit(rateLimit.key(), identity, rateLimit.count(), rateLimit.time(),
                rateLimit.timeUnit(), rateLimit.message());
        return true;
    }

    public void checkUserRateLimit(String key, long userId, int limit, long time, TimeUnit unit, String message) {
        checkRateLimit(key, "u:" + userId, limit, time, unit, message);
    }

    private void checkRateLimit(String key, String identity, int limit, long time, TimeUnit unit, String message) {
        String redisKey = "rate_limit:" + key + ":" + identity;

        try {
            // 先原子性地创建 key 并设置过期时间（SET NX EX）
            // 即使后续 increment 前崩溃，key 也有 TTL，不会永久锁定用户
            redisTemplate.opsForValue()
                    .setIfAbsent(redisKey, 0, time, unit);

            // 自增计数
            Long count = redisTemplate.opsForValue().increment(redisKey);

            // 判断是否超限（count 为 null 时放行，fail-open）
            if (count != null && count > limit) {
                log.warn("接口限流触发: identity={}, key={}, count={}", identity, key, count);
                throw new BusinessException(ResultCode.INTERVIEW_LIMIT_EXCEEDED, message);
            }
        } catch (BusinessException e) {
            throw e; // 限流异常透传
        } catch (Exception e) {
            // Redis 不可用时 fail-open：记录错误但放行请求
            log.error("限流 Redis 异常，放行请求: key={}, identity={}", key, identity, e);
        }
    }

    /**
     * 获取客户端真实 IP（考虑反向代理场景）
     */
    private String getClientIp(HttpServletRequest request) {
        // 反向代理/负载均衡场景：从 X-Forwarded-For 取第一个
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty() && !"unknown".equalsIgnoreCase(xff)) {
            return xff.split(",")[0].trim();
        }
        // 其他常见代理头
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isEmpty()) {
            return realIp;
        }
        return request.getRemoteAddr();
    }
}
