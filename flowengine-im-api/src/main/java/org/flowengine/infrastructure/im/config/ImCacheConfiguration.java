package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.util.concurrent.TimeUnit;

/**
 * IM 基础设施层缓存配置
 * <p>
 * 定义 IM 模块专用的 Caffeine 缓存和 Redis 模板。
 * 这些 bean 供 ImCacheWarmUpService 和其他 IM 服务使用。
 *
 * @author 陈伟华
 */
@Configuration
public class ImCacheConfiguration {

    /**
     * 【2026-08-08 修复】构造 GenericJackson2JsonRedisSerializer 时使用自定义 ObjectMapper，
     * 注册 JavaTimeModule 以支持 {@code LocalDateTime/LocalDate/Instant} 序列化（如 MessageDTO.sendTime）。
     * <p>
     * 原因：默认 {@code GenericJackson2JsonRedisSerializer()} 的 ObjectMapper 没有 JavaTimeModule，
     * 缓存 MessageDTO 时报：
     * {@code Java 8 date/time type java.time.LocalDateTime not supported by default}。
     */
    private GenericJackson2JsonRedisSerializer buildImRedisJsonSerializer() {
        ObjectMapper om = new ObjectMapper();
        // 允许 Jackson 访问 private 字段（缓存对象重建时需要）
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // 不抛未知属性的异常（兼容性更好）
        om.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        // 关键：注册 Java 8 时间模块
        om.registerModule(new JavaTimeModule());
        // 时间输出为 ISO-8601 字符串，而不是 [秒,纳秒] 数组
        om.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
        // 启用默认类型信息（让 GenericJackson2JsonRedisSerializer 能正确反序列化为原对象类型）
        om.activateDefaultTyping(
                BasicPolymorphicTypeValidator.builder()
                        .allowIfBaseType(Object.class)
                        .build(),
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(om);
    }

    @Bean("imRedisTemplate")
    public RedisTemplate<String, Object> imRedisTemplate(
            @Qualifier("lettuceConnectionFactory") RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        GenericJackson2JsonRedisSerializer jsonSerializer = buildImRedisJsonSerializer();
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(jsonSerializer);
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean("imUserInfoCache")
    public Cache<String, Object> imUserInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(500_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .build();
    }

    @Bean("imGroupInfoCache")
    public Cache<String, Object> imGroupInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(100_000)
                .expireAfterWrite(60, TimeUnit.MINUTES)
                .build();
    }

    @Bean("imHotspotCache")
    public Cache<String, Object> imHotspotCache() {
        return Caffeine.newBuilder()
                .maximumSize(500_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .build();
    }

    @Bean("imSearchSuggestCache")
    public Cache<String, Object> imSearchSuggestCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .build();
    }
}
