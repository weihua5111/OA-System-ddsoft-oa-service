package org.flowengine.search.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.diagnostics.RedisTarget;
import org.flowengine.common.redis.diagnostics.RedissonClientFactory;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Search模块 Redisson配置
 * 提供分布式锁和缓存支持
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
public class SearchRedissonConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private int port;

    @Value("${spring.data.redis.password:}")
    private String password;

    @Value("${spring.data.redis.database:0}")
    private int database;

    // 心跳与连接回收参数统一由 flowengine.redis.* 注入，避免各模块硬编码后与 dev/prod 配置脱节
    @Value("${flowengine.redis.timeout:10000}")
    private int timeout;

    @Value("${flowengine.redis.connect-timeout:10000}")
    private int connectTimeout;

    @Value("${flowengine.redis.idle-connection-timeout:60000}")
    private int idleConnectionTimeout;

    @Value("${flowengine.redis.ping-connection-interval:60000}")
    private int pingConnectionInterval;

    @Bean(name = "searchRedissonClient", destroyMethod = "shutdown")
    public RedissonClient redissonClient() {
        Config config = new Config();
        String addr = String.format("redis://%s:%d", host, port);

        var serverConfig = config.useSingleServer()
                .setAddress(addr)
                .setDatabase(database)
                .setConnectionMinimumIdleSize(5)
                .setConnectionPoolSize(10)
                .setConnectTimeout(connectTimeout)
                .setTimeout(timeout)
                .setIdleConnectionTimeout(idleConnectionTimeout)
                .setPingConnectionInterval(pingConnectionInterval)
                .setRetryAttempts(3)
                .setRetryInterval(1500);

        if (password != null && !password.isBlank()) {
            serverConfig.setPassword(password);
        }

        log.info("初始化Search模块Redisson客户端: {}", addr);
        // 经工厂创建：连接失败时会额外输出一份白话诊断（原因 + 修复建议），原始异常仍作为 cause 保留
        return RedissonClientFactory.create(
                new RedisTarget(host, port, database, password),
                config,
                "searchRedissonClient（Search模块 Redisson 客户端，定义于 SearchRedissonConfig）");
    }
}
