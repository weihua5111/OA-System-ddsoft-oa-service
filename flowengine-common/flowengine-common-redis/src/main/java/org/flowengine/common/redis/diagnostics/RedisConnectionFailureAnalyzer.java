package org.flowengine.common.redis.diagnostics;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.core.env.Environment;

/**
 * Redis 连接失败启动分析器
 * <p>
 * 兜底作用：项目里有多个 Redisson / RedisTemplate / RedisMessageListenerContainer Bean，
 * 不可能逐个改造。这里注册成 Spring Boot 的 FailureAnalyzer，无论哪个 Redis Bean
 * 创建失败还是启动（afterPropertiesSet / lifecycle start）失败，启动失败的最末尾
 * 都会追加一段「Description + Action」白话说明。
 * <p>
 * 之所以泛型用 {@link Throwable} 而不是 {@link org.springframework.beans.factory.BeanCreationException}，
 * 是因为 {@code RedisMessageListenerContainer} 等 Bean 在 lifecycle start 阶段失败时，
 * Spring 抛的是 {@link org.springframework.context.ApplicationContextException}（而非 BeanCreationException），
 * 用 Throwable 兜底才能两种都兜住。
 * <p>
 * 注册位置：META-INF/spring.factories
 *
 * @author 陈伟华
 */
public class RedisConnectionFailureAnalyzer extends AbstractFailureAnalyzer<Throwable> {

    private final Environment environment;

    public RedisConnectionFailureAnalyzer(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, Throwable cause) {
        Throwable redisFailure = RedisConnectionDiagnostics.findRedisFailure(rootFailure);
        if (redisFailure == null) {
            return null;
        }

        RedisTarget target = RedisTarget.from(environment);
        RedisDiagnosis diagnosis = RedisConnectionDiagnostics.diagnose(target, redisFailure);

        StringBuilder description = new StringBuilder();
        description.append(diagnosis.headline()).append('\n');
        description.append("连接地址：").append(target.address())
                .append("，库号 database=").append(target.database())
                .append("，密码：").append(target.hasPassword()
                        ? "已配置(" + target.maskedPassword() + ")" : "未配置").append('\n');
        description.append("判断依据：").append(diagnosis.detail()).append('\n');
        if (diagnosis.evidence() != null && !diagnosis.evidence().isEmpty()) {
            description.append("Redis 服务端原话：").append(diagnosis.evidence()).append('\n');
        }
        description.append("（注：Redisson 会把密码错误、未设密码也报成 "
                + "\"Unable to connect to Redis server\"，以上结论为实际连接探测所得）");

        StringBuilder action = new StringBuilder();
        for (int i = 0; i < diagnosis.fixes().size(); i++) {
            action.append(i + 1).append(") ").append(diagnosis.fixes().get(i)).append('\n');
        }

        return new FailureAnalysis(description.toString(), action.toString(), cause);
    }
}
