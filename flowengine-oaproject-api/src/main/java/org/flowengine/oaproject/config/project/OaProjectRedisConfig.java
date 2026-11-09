package org.flowengine.oaproject.config.project;

import org.flowengine.common.redis.diagnostics.RedisTarget;
import org.flowengine.common.redis.diagnostics.RedissonClientFactory;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * OA项目管理模块Redis配置（包含分布式锁）
 * <p>
 * 高性能安全约束：
 * - 分布式锁使用Redisson实现
 * - 缓存Key使用独立命名空间
 * - 防止缓存穿透、雪崩、击穿
 * <p>
 * 2026-09-11：Spring Boot 4 / Spring Data Redis 已移除
 * {@code Jackson2JsonRedisSerializer}，改用 {@link RedisSerializer#json()}。
 *
 * @author 陈伟华
 */
@Configuration
public class OaProjectRedisConfig {

    private static final Logger log = LoggerFactory.getLogger(OaProjectRedisConfig.class);

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    @Value("${spring.data.redis.database:0}")
    private int redisDatabase;

    // 心跳与连接回收参数统一由 flowengine.redis.* 注入，避免各模块硬编码后与 dev/prod 配置脱节
    @Value("${flowengine.redis.timeout:10000}")
    private int timeout;

    @Value("${flowengine.redis.connect-timeout:10000}")
    private int connectTimeout;

    @Value("${flowengine.redis.idle-connection-timeout:60000}")
    private int idleConnectionTimeout;

    @Value("${flowengine.redis.ping-connection-interval:60000}")
    private int pingConnectionInterval;

    /** 项目管理模块缓存前缀 */
    public static final String CACHE_KEY_PREFIX = "oaproject:";

    /** 项目详情缓存前缀 */
    public static final String CACHE_PROJECT = CACHE_KEY_PREFIX + "project:";

    /** 项目列表缓存前缀 */
    public static final String CACHE_PROJECT_LIST = CACHE_KEY_PREFIX + "project:list:";

    /** 项目统计缓存前缀 */
    public static final String CACHE_PROJECT_STATS = CACHE_KEY_PREFIX + "project:stats:";

    /** 分布式锁前缀 */
    public static final String LOCK_PREFIX = "oaproject:lock:";

    /** 限流前缀 */
    public static final String RATE_LIMIT_PREFIX = "oaproject:ratelimit:";

    /** 默认缓存过期时间：30分钟 */
    public static final long DEFAULT_TTL_SECONDS = 30 * 60;

    /** 列表缓存过期时间：5分钟 */
    public static final long LIST_TTL_SECONDS = 5 * 60;

    /** 统计缓存过期时间：10分钟 */
    public static final long STATS_TTL_SECONDS = 10 * 60;

    /**
     * Redisson客户端（分布式锁）
     */
    @Bean("oaprojectRedissonClient")
    public RedissonClient oaprojectRedissonClient() {
        Config config = new Config();
        String address = "redis://" + redisHost + ":" + redisPort;
        var serverConfig = config.useSingleServer()
                .setAddress(address)
                .setDatabase(redisDatabase)
                .setConnectionPoolSize(10)
                .setConnectionMinimumIdleSize(5)
                .setConnectTimeout(connectTimeout)
                .setTimeout(timeout)
                .setIdleConnectionTimeout(idleConnectionTimeout)
                .setPingConnectionInterval(pingConnectionInterval);
        if (redisPassword != null && !redisPassword.isEmpty()) {
            serverConfig.setPassword(redisPassword);
        }
        log.info("[OaProject] Redisson客户端初始化，地址: {}", address);
        // 经工厂创建：连接失败时会额外输出一份白话诊断（原因 + 修复建议），原始异常仍作为 cause 保留
        return RedissonClientFactory.create(
                new RedisTarget(redisHost, redisPort, redisDatabase, redisPassword),
                config,
                "oaprojectRedissonClient（OA项目管理模块 Redisson 客户端，定义于 OaProjectRedisConfig）");
    }

    /**
     * 项目管理模块专用RedisTemplate
     */
    @Bean("oaprojectRedisTemplate")
    public RedisTemplate<String, Object> oaprojectRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        RedisSerializer<Object> jsonSerializer = RedisSerializer.json();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        log.info("[OaProject] Redis模板初始化完成，缓存前缀: {}", CACHE_KEY_PREFIX);
        return template;
    }
}
