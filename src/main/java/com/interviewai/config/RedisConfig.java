package com.interviewai.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Redis 配置 — 序列化 + 缓存抽象（@Cacheable）
 * <p>
 * 缓存策略（2026-08-10 新增，配合缓存改造）：
 * - hybridSearch      : 知识库检索结果，TTL 15 分钟（一次命中省 2 次 AI API 调用：Embedding + Reranker）
 * - experienceHot     : 热门面经列表，TTL 5 分钟（读多写少）
 * - experienceDetail  : 面经详情，TTL 5 分钟（缓存窗口内 view_count 不重复计数，对热数据防刷有利）
 * - key 统一走 KeyGenerator（方法名 + 全参数 MD5），userId 在参数中天然隔离用户，防跨用户数据泄漏
 */
@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // Key 用 String 序列化
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // Value 用 JSON 序列化（带 JavaTimeModule，支持 LocalDateTime 实体）
        GenericJackson2JsonRedisSerializer jsonSerializer = jsonSerializer();
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }

    /**
     * JSON 序列化器：注册 JavaTimeModule 处理 LocalDateTime（否则缓存含时间字段的实体反序列化报错），
     * 时间序列化为 ISO 字符串而非时间戳，可读性更好
     * <p>
     * 必须 activateDefaultTyping：写入 @class 类型头，缓存读出时才能还原成具体 VO
     * （否则 List&lt;KnowledgeVO&gt; 会被反序列化成 List&lt;LinkedHashMap&gt;，触发 ClassCastException）。
     * Redis 只存本服务自己写入的数据，类型头无不可信输入风险。
     */
    private GenericJackson2JsonRedisSerializer jsonSerializer() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        objectMapper.activateDefaultTyping(
                objectMapper.getPolymorphicTypeValidator(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(objectMapper);
    }

    /**
     * 缓存管理器：JSON 序列化（带 @class 类型头，可正确还原泛型 List），按 cache 名独立 TTL
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(jsonSerializer()))
                .entryTtl(Duration.ofMinutes(15));

        Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();
        cacheConfigs.put("hybridSearch", defaultConfig.entryTtl(Duration.ofMinutes(15)));
        cacheConfigs.put("experienceHot", defaultConfig.entryTtl(Duration.ofMinutes(5)));
        cacheConfigs.put("experienceDetail", defaultConfig.entryTtl(Duration.ofMinutes(5)));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigs)
                .build();
    }

    /**
     * 通用缓存 key 生成器：方法名 + 全部参数（MD5 定长，防止超长 keyword 撑爆 Redis key）
     * 参数中包含 userId，不同用户的缓存天然隔离
     */
    @Bean("cacheKeyGenerator")
    public KeyGenerator cacheKeyGenerator() {
        return (target, method, params) -> DigestUtils.md5DigestAsHex(
                (method.getName() + Arrays.deepToString(params)).getBytes(StandardCharsets.UTF_8));
    }
}
