package com.interviewai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * JWT 密钥启动校验 — 非 dev 环境禁止使用公开兜底值（防 Token 伪造）
 * <p>
 * dev profile 允许本地开发兜底（数据在本地，风险可接受）；
 * 生产/预发若未设置 JWT_SECRET 或仍是公开兜底值，直接启动失败，杜绝"带病上线"。
 */
@Slf4j
@Component
@Profile("!dev")
public class JwtSecretValidator implements InitializingBean {

    /** 曾作为明文占位出现过的公开兜底值（任何知晓者都可伪造 Token） */
    private static final String[] PUBLIC_FALLBACKS = {
            "your-jwt-secret-here",
            "interview-ai-jwt-secret-change-in-production"
    };

    @Value("${jwt.secret}")
    private String secret;

    @Override
    public void afterPropertiesSet() {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "非 dev 环境必须设置 JWT_SECRET 环境变量（生成命令：openssl rand -base64 32），拒绝使用空密钥启动");
        }
        for (String fallback : PUBLIC_FALLBACKS) {
            if (fallback.equals(secret)) {
                throw new IllegalStateException(
                        "JWT_SECRET 仍为公开兜底值（" + fallback + "），Token 可被伪造，拒绝启动。请设置强随机密钥");
            }
        }
        log.info("JWT 密钥校验通过（非 dev 环境使用自定义密钥）");
    }
}
