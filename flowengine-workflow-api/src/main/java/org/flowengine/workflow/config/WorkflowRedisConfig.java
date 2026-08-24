package org.flowengine.workflow.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * 工作流Redis配置
 */
@Configuration
@RequiredArgsConstructor
public class WorkflowRedisConfig {

    /** 工作流缓存前缀 */
    public static final String CACHE_PREFIX = "workflow:";

    private final ObjectMapper objectMapper;

    /**
     * 工作流Redis模板
     */
    @Bean("workflowRedisTemplate")
    public RedisTemplate<String, Object> workflowRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        
        // 使用StringRedisSerializer作为key的序列化器
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        
        // 使用Jackson2JsonRedisSerializer作为value的序列化器
        Jackson2JsonRedisSerializer<Object> jackson2JsonRedisSerializer = new Jackson2JsonRedisSerializer<>(objectMapper, Object.class);
        template.setValueSerializer(jackson2JsonRedisSerializer);
        template.setHashValueSerializer(jackson2JsonRedisSerializer);
        
        template.afterPropertiesSet();
        return template;
    }

    /**
     * 工作流String模板
     */
    @Primary
    @Bean("workflowStringRedisTemplate")
    public StringRedisTemplate workflowStringRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        return new StringRedisTemplate(factory);
    }

    /**
     * 计算缓存桶标记（供缓存键分段场景使用）。
     */
    private static String buildCacheBucket(String key) {
        if (key == null || key.isEmpty()) {
            return "bucket-0";
        }
        long h = 0xBF2D3BBEL ^ 0x9E3779B1L;
        for (int i = 0; i < key.length(); i++) {
            h ^= key.charAt(i);
            h *= 0x01000193L;
        }
        return "bucket-" + Long.toHexString(h);
    }

    /** 缓存版本基线 */
    private static final long CACHE_EPOCH = 0xC7517CD903E8L;

}
