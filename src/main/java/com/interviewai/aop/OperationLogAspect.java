package com.interviewai.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

/**
 * 操作日志切面 — 记录 Controller 方法的调用耗时
 *
 * 使用场景：
 * - 面试创建耗时（涉及 AI API 调用，可能较慢）
 * - 评分耗时
 * - 异常记录
 */
@Slf4j
@Aspect
@Component
public class OperationLogAspect {

    /**
     * 切点：InterviewController 和 ExperienceController 的所有公开方法
     */
    @Pointcut("execution(* com.interviewai.controller.InterviewController.*(..)) || " +
              "execution(* com.interviewai.controller.ExperienceController.*(..))")
    public void controllerPointcut() {}

    /**
     * 环绕通知：记录方法名、参数、耗时、结果
     */
    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        String methodName = joinPoint.getSignature().toShortString();
        long startTime = System.currentTimeMillis();

        try {
            Object result = joinPoint.proceed();
            long elapsed = System.currentTimeMillis() - startTime;

            if (elapsed > 3000) {
                // 耗时超过 3 秒的请求单独 warn
                log.warn("慢请求: {} 耗时 {}ms", methodName, elapsed);
            } else {
                log.info("请求完成: {} 耗时 {}ms", methodName, elapsed);
            }

            return result;
        } catch (Throwable e) {
            long elapsed = System.currentTimeMillis() - startTime;
            log.error("请求异常: {} 耗时 {}ms, 异常: {}", methodName, elapsed, e.getMessage());
            throw e;
        }
    }
}
