package com.interviewai.config;

import com.interviewai.service.impl.ExperienceServiceImpl;
import com.interviewai.service.impl.HybridSearchServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cache.interceptor.KeyGenerator;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 缓存 Key 生成器单元测试
 * <p>
 * 验证：同参数幂等 / 不同参数（含 userId、topK、keyword）隔离 / 方法名参与 key。
 * 其中 userId 隔离是数据安全底线——防止跨用户检索结果互相命中（数据泄漏）。
 */
@DisplayName("缓存 Key 生成器")
class CacheKeyGeneratorTest {

    private final KeyGenerator keyGenerator = new RedisConfig().cacheKeyGenerator();

    private Method searchMethod() throws NoSuchMethodException {
        return HybridSearchServiceImpl.class.getMethod("hybridSearch", String.class, Long.class, int.class);
    }

    private Method hotMethod() throws NoSuchMethodException {
        return ExperienceServiceImpl.class.getMethod("getHot", int.class);
    }

    @Test
    @DisplayName("同方法同参数：key 幂等（二次检索命中同一缓存）")
    void sameParamsProduceSameKey() throws Exception {
        assertEquals(keyGenerator.generate(null, searchMethod(), "java", 1L, 5),
                keyGenerator.generate(null, searchMethod(), "java", 1L, 5));
    }

    @Test
    @DisplayName("不同 userId：key 不同（跨用户数据隔离，防数据泄漏）")
    void differentUserIdProduceDifferentKey() throws Exception {
        assertNotEquals(keyGenerator.generate(null, searchMethod(), "java", 1L, 5),
                keyGenerator.generate(null, searchMethod(), "java", 2L, 5));
    }

    @Test
    @DisplayName("不同 keyword / topK：key 不同")
    void differentQueryProduceDifferentKey() throws Exception {
        assertNotEquals(keyGenerator.generate(null, searchMethod(), "java", 1L, 5),
                keyGenerator.generate(null, searchMethod(), "spring", 1L, 5));
        assertNotEquals(keyGenerator.generate(null, searchMethod(), "java", 1L, 5),
                keyGenerator.generate(null, searchMethod(), "java", 1L, 10));
    }

    @Test
    @DisplayName("不同方法同参数：key 不同（方法名参与，防跨方法误命中）")
    void differentMethodProduceDifferentKey() throws Exception {
        assertNotEquals(keyGenerator.generate(null, searchMethod(), "java", 1L, 5),
                keyGenerator.generate(null, hotMethod(), 5));
    }

    @Test
    @DisplayName("key 为 MD5 定长（32 位 hex），超长 keyword 不撑爆 Redis key")
    void keyIsFixedLengthMd5() throws Exception {
        String longKeyword = "veryLongKeyword".repeat(100);  // 1200 字符
        String key = (String) keyGenerator.generate(null, searchMethod(), longKeyword, 1L, 5);
        assertEquals(32, key.length());
    }
}
