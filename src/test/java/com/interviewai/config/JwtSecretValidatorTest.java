package com.interviewai.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * JwtSecretValidator 启动校验测试
 * 业务后果：非 dev 环境用公开兜底/空密钥启动 → 直接拒绝（Token 可被伪造）
 */
class JwtSecretValidatorTest {

    private JwtSecretValidator newValidator() {
        return new JwtSecretValidator();
    }

    @Test
    void 公开兜底值yourJwtSecretHere_拒绝启动() {
        JwtSecretValidator validator = newValidator();
        ReflectionTestUtils.setField(validator, "secret", "your-jwt-secret-here");
        assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
    }

    @Test
    void 旧公开兜底值changeInProduction_拒绝启动() {
        JwtSecretValidator validator = newValidator();
        ReflectionTestUtils.setField(validator, "secret", "interview-ai-jwt-secret-change-in-production");
        assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
    }

    @Test
    void 空或空白密钥_拒绝启动() {
        JwtSecretValidator validator = newValidator();
        ReflectionTestUtils.setField(validator, "secret", "   ");
        assertThrows(IllegalStateException.class, validator::afterPropertiesSet);
    }

    @Test
    void 自定义强密钥_正常启动() {
        JwtSecretValidator validator = newValidator();
        ReflectionTestUtils.setField(validator, "secret", "a-strong-random-secret-1234567890abcdef");
        assertDoesNotThrow(validator::afterPropertiesSet);
    }
}
