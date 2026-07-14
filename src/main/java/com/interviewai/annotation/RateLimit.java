package com.interviewai.annotation;

import java.lang.annotation.*;
import java.util.concurrent.TimeUnit;

/**
 * 接口限流注解
 * 使用 Redis 滑动窗口算法，限制接口调用频率
 *
 * 使用示例：
 * @RateLimit(key = "interview_start", count = 10, time = 1, timeUnit = TimeUnit.DAYS)
 * 表示每人每天最多调用 10 次
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /** 限流的业务 key（如 "interview_start"、"answer_submit"） */
    String key() default "default";

    /** 在 time 时间内允许的最大次数 */
    int count() default 10;

    /** 时间周期 */
    int time() default 1;

    /** 时间单位 */
    TimeUnit timeUnit() default TimeUnit.DAYS;

    /** 超出限制时的提示信息 */
    String message() default "操作过于频繁，请稍后再试";
}
