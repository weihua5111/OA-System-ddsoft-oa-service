package org.flowengine.common.redis.diagnostics;

import org.springframework.core.env.Environment;

/**
 * Redis 连接目标（地址 + 库号 + 密码）
 *
 * @author 陈伟华
 */
public record RedisTarget(String host, int port, int database, String password) {

    /** 从 Spring 环境中读取，缺省值与 Spring Boot Redis 自动配置保持一致 */
    public static RedisTarget from(Environment environment) {
        if (environment == null) {
            return new RedisTarget("localhost", 6379, 0, "");
        }
        String host = environment.getProperty("spring.data.redis.host", "localhost");
        Integer port = environment.getProperty("spring.data.redis.port", Integer.class, 6379);
        Integer database = environment.getProperty("spring.data.redis.database", Integer.class, 0);
        String password = environment.getProperty("spring.data.redis.password", "");
        return new RedisTarget(host, port, database, password);
    }

    public String address() {
        return host + ":" + port;
    }

    public boolean hasPassword() {
        return password != null && !password.isEmpty();
    }

    /** 密码脱敏，避免明文打进日志 */
    public String maskedPassword() {
        if (!hasPassword()) {
            return "";
        }
        int len = password.length();
        if (len <= 4) {
            return "*".repeat(len);
        }
        return password.substring(0, 2) + "*".repeat(len - 4) + password.substring(len - 2);
    }
}
