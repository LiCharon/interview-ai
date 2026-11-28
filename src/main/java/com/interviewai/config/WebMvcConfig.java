package com.interviewai.config;

import com.interviewai.interceptor.JwtInterceptor;
import com.interviewai.interceptor.RateLimitInterceptor;
import com.interviewai.interceptor.RoleInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;

/**
 * WebMvc 配置 — 跨域 + 拦截器注册
 * 拦截器执行顺序：JwtInterceptor → RateLimitInterceptor
 * JWT 先验证身份并设置 userId，限流拦截器依赖 userId
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Resource
    private JwtInterceptor jwtInterceptor;

    @Resource
    private RateLimitInterceptor rateLimitInterceptor;

    @Resource
    private RoleInterceptor roleInterceptor;

    /**
     * 跨域配置（开发阶段允许所有来源，生产需收紧）
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 注册拦截器（JWT 先验证 → 限流后检查）
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 第1层：JWT 认证（给 request 设置 userId）
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/user/register",
                        "/api/user/login",
                        "/api/experience/list",
                        "/api/experience/hot",
                        "/api/experience/*",
                        "/api/knowledge/public/**",
                        "/doc.html",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/webjars/**",
                        "/error"
                );

        // 第2层：角色校验（只拦 @RequireRole 标注的接口；角色取自 JWT，不查库）
        registry.addInterceptor(roleInterceptor)
                .addPathPatterns("/api/**");

        // 第3层：接口限流（已登录用户用 userId，未登录用户用 IP 降级）
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        // 注意：/api/user/login 和 /api/user/register 不再排除，
                        // 由 @RateLimit 注解按 IP 限流，防止暴力破解
                        "/api/experience/list",
                        "/api/experience/hot",
                        "/api/experience/*",
                        "/api/knowledge/public/**",
                        "/doc.html",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/webjars/**",
                        "/error"
                );
    }
}
