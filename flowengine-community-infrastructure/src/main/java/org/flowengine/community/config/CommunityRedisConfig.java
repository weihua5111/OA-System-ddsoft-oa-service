package org.flowengine.community.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * 社区模块独立Redis缓存配置
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.3节要求：
 * - 每个模块必须使用独立的Redis缓存命名空间
 * - 缓存key遵循规范：community:业务域:主键
 * - 热点数据必须加Redis缓存，设置独立的过期时间
 * </p>
 * <p>
 * 注意：Spring Boot 4 移除了 Jackson2JsonRedisSerializer 和 GenericJackson2JsonRedisSerializer，
 * 本配置使用 StringRedisSerializer，JSON序列化由调用方负责
 * </p>
 * <p>
 * 配置开关：flowengine.community.redis.enabled（默认true）
 */
@AutoConfiguration
public class CommunityRedisConfig {

    public static final String CACHE_KEY_PREFIX = "community:";
    public static final String CACHE_ARTICLE = CACHE_KEY_PREFIX + "article:";
    public static final String CACHE_COMMENT = CACHE_KEY_PREFIX + "comment:";
    public static final String CACHE_QUESTION = CACHE_KEY_PREFIX + "question:";
    public static final String CACHE_VOTE = CACHE_KEY_PREFIX + "vote:";
    public static final String CACHE_ACTIVITY = CACHE_KEY_PREFIX + "activity:";
    public static final String CACHE_NOTICE = CACHE_KEY_PREFIX + "notice:";
    public static final String CACHE_USER = CACHE_KEY_PREFIX + "user:";
    public static final String CACHE_QUESTIONNAIRE = CACHE_KEY_PREFIX + "questionnaire:";
    public static final String CACHE_TESTPAPER = CACHE_KEY_PREFIX + "testpaper:";
    public static final String CACHE_EBOOK = CACHE_KEY_PREFIX + "ebook:";
    public static final String CACHE_STATS = CACHE_KEY_PREFIX + "stats:";
    public static final String CACHE_INTERACTION = CACHE_KEY_PREFIX + "interaction:";
    public static final String CACHE_LOCK = CACHE_KEY_PREFIX + "lock:";
    public static final String CACHE_IDEMPOTENT = CACHE_KEY_PREFIX + "idem:";

    @Bean("communityRedisTemplate")
    public RedisTemplate<String, Object> communityRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(stringSerializer);
        template.setHashValueSerializer(stringSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean("communityStringRedisTemplate")
    public StringRedisTemplate communityStringRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        StringRedisTemplate template = new StringRedisTemplate();
        template.setConnectionFactory(factory);
        return template;
    }
}
