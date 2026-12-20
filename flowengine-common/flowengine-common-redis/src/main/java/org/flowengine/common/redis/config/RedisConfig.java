package org.flowengine.common.redis.config;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.resource.DefaultClientResources;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.redisson.spring.starter.RedissonAutoConfigurationV2;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis配置类
 *
 */
@Data
@NoArgsConstructor
@AutoConfiguration
@Import(RedissonAutoConfigurationV2.class)
public class RedisConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private int port;

    @Value("${spring.data.redis.password:}")
    private String password;

    @Value("${spring.data.redis.database:0}")
    private int database;

    /**
     * 连接池参数。20261219-chenweihua：此前硬编码 8/4/1 且不设 maxWait，
     * application-dev/prod.yml 里的 spring.data.redis.lettuce.pool.* 全部被旁路；
     * 未设 maxWait 时 GenericObjectPool 默认 -1 = 池满后无限阻塞，是多个接口非 SQL 耗时偏高的结构性原因。
     * 默认值保持改动前的行为，dev/prod 走各自 yml 的配置。
     */
    @Value("${spring.data.redis.lettuce.pool.max-active:8}")
    private int poolMaxActive;

    @Value("${spring.data.redis.lettuce.pool.max-idle:4}")
    private int poolMaxIdle;

    @Value("${spring.data.redis.lettuce.pool.min-idle:1}")
    private int poolMinIdle;

    @Value("${spring.data.redis.lettuce.pool.max-wait:100ms}")
    private Duration poolMaxWait;

    /**
     * Lettuce 连接工厂（用于执行原生 Redis 命令）
     * 命名为 redissonConnectionFactory 以兼容所有使用 @Qualifier("redissonConnectionFactory") 的组件
     * 同时 @Primary 确保无 Qualifier 的注入也能命中此 Bean
     */
    @Primary
    @Bean("redissonConnectionFactory")
    public LettuceConnectionFactory lettuceConnectionFactory() {
        RedisStandaloneConfiguration serverConfig = new RedisStandaloneConfiguration();
        serverConfig.setHostName(host);
        serverConfig.setPort(port);
        serverConfig.setDatabase(database);
        if (password != null && !password.isEmpty()) {
            serverConfig.setPassword(password);
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        GenericObjectPoolConfig poolConfig = new GenericObjectPoolConfig();
        poolConfig.setMaxTotal(poolMaxActive);
        poolConfig.setMaxIdle(poolMaxIdle);
        poolConfig.setMinIdle(poolMinIdle);
        poolConfig.setMaxWait(poolMaxWait);

        LettuceClientConfiguration clientConfig = LettucePoolingClientConfiguration.builder()
                .commandTimeout(java.time.Duration.ofSeconds(10))
                .poolConfig(poolConfig)
                .build();

        LettuceConnectionFactory factory = new LettuceConnectionFactory(serverConfig, clientConfig);
        factory.afterPropertiesSet();
        return factory;
    }

    /**
     * lettuceConnectionFactory 别名，兼容部分组件仍使用 @Qualifier("lettuceConnectionFactory")
     * 与 redissonConnectionFactory 指向同一个 Bean 实例
     */
    @Bean("lettuceConnectionFactory")
    public LettuceConnectionFactory lettuceConnectionFactoryAlias(
            @Qualifier("redissonConnectionFactory") LettuceConnectionFactory factory) {
        return factory;
    }

    /**
     * 独立的 Lettuce RedisClient（用于直连执行原生 Redis 命令，不走 Spring Data Redis）
     */
    @Bean("lettuceRedisClient")
    public RedisClient lettuceRedisClient() {
        RedisURI uri;
        if (password != null && !password.isEmpty()) {
            uri = RedisURI.builder()
                    .withHost(host)
                    .withPort(port)
                    .withDatabase(database)
                    .withPassword(password)
                    .build();
        } else {
            uri = RedisURI.builder()
                    .withHost(host)
                    .withPort(port)
                    .withDatabase(database)
                    .build();
        }
        return RedisClient.create(DefaultClientResources.builder()
                .ioThreadPoolSize(2)
                .computationThreadPoolSize(2)
                .build(), uri);
    }

    /**
     * 通用 Object RedisTemplate（JSON 序列化）。
     * 2026-09-04-陈伟华-加 @Primary 修复 HomeScheduledTask 写入 Long 报 ClassCastException 的 bug：
     * 旧版本与 HttpClientConfig 中同名的 redisTemplate Bean 冲突，被后者（StringRedisSerializer）覆盖，
     * 导致所有通过类型注入 RedisTemplate<String, Object> 的位置拿到的都是 String 序列化版本，
     * 写入 Long / List / 任意非 String 的 Object 时触发 StringRedisSerializer 的强转异常。
     * 加 @Primary 强制以本 Bean 为准，存 Object 可正常工作。
     */
    @Primary
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        RedisSerializer<Object> jsonSerializer = RedisSerializer.json();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public RedisTemplate<byte[], byte[]> rawRedisTemplate(
            RedisConnectionFactory connectionFactory) {
        RedisTemplate<byte[], byte[]> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(RedisSerializer.byteArray());
        template.setValueSerializer(RedisSerializer.byteArray());
        template.setHashKeySerializer(RedisSerializer.byteArray());
        template.setHashValueSerializer(RedisSerializer.byteArray());
        template.afterPropertiesSet();
        return template;
    }
}
