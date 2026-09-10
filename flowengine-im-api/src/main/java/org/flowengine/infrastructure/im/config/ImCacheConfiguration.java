package org.flowengine.infrastructure.im.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.util.concurrent.TimeUnit;

/**
 * IM 基础设施层缓存配置
 * <p>
 * 定义 IM 模块专用的 Caffeine 缓存和 Redis 模板。
 * 这些 bean 供 ImCacheWarmUpService 和其他 IM 服务使用。
 * <p>
 * 20260911：Spring Boot 4 / Spring Data Redis 已移除
 * {@code GenericJackson2JsonRedisSerializer}，改用 {@link RedisSerializer#json()}。
 *
 * @author 陈伟华
 */
@Configuration
public class ImCacheConfiguration {

    @Bean("imRedisTemplate")
    public RedisTemplate<String, Object> imRedisTemplate(
            @Qualifier("lettuceConnectionFactory") RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        RedisSerializer<Object> jsonSerializer = RedisSerializer.json();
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
