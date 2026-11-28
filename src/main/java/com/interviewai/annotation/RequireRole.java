package com.interviewai.annotation;

import com.interviewai.common.UserRole;

import java.lang.annotation.*;

/**
 * 角色校验注解 — 标注在需要特定业务角色的接口或控制器上。
 * <p>
 * 由 {@link com.interviewai.interceptor.RoleInterceptor} 读取，角色来源是 JWT 的 role claim，
 * 不在拦截器里查库。未标注的接口不做角色限制。
 * <p>
 * 使用示例：
 * <pre>
 * &#64;RequireRole(UserRole.MAINTAINER)
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {

    /** 允许访问的角色，默认仅资料维护者 */
    String[] value() default {UserRole.MAINTAINER};
}
