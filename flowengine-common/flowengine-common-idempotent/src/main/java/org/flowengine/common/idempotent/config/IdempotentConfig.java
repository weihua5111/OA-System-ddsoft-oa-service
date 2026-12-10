package org.flowengine.common.idempotent.config;

import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.common.idempotent.RedissonIdempotentSupport;
import org.flowengine.common.idempotent.aspectj.IdempotentAspect;
import org.flowengine.common.idempotent.aspectj.RepeatSubmitAspect;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConfiguration;

/**
 * 幂等功能配置
 *
 * <p>本模块的 bean 全部在这里装配，类上一律不加 {@code @Service}/{@code @Component}：
 * 主应用用 {@code scanBasePackages=org.flowengine} 全量扫描，注解与 {@code @Bean} 同时存在
 * 会注册出两个实例，切面被叠加执行两次。
 */
@AutoConfiguration(after = RedisConfiguration.class)
public class IdempotentConfig {

    @Bean
    public RepeatSubmitAspect repeatSubmitAspect() {
        return new RepeatSubmitAspect();
    }

    /**
     * 幂等锁原语。
     *
     * <p>以 RedissonClient 存在为前置：Redisson 由 {@code flowengine-common-redis} 带入，
     * 只依赖本模块而不带 Redisson 的精简应用会跳过这两条 bean，
     * 不会因为缺 {@code RedissonClient} 直接在启动期炸掉。
     */
    @Bean
    @ConditionalOnSingleCandidate(RedissonClient.class)
    @ConditionalOnMissingBean
    public IdempotentSupport idempotentSupport(RedissonClient redissonClient) {
        return new RedissonIdempotentSupport(redissonClient);
    }

    /**
     * 注解式幂等切面。可用 {@code flowengine.idempotent.aspect-enabled=false} 整体关闭，
     * 关闭后 {@code @Idempotent} 不再拦截，用于排障时快速排除幂等层干扰。
     */
    @Bean
    @ConditionalOnSingleCandidate(IdempotentSupport.class)
    @ConditionalOnProperty(prefix = "flowengine.idempotent", name = "aspect-enabled",
            havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean
    public IdempotentAspect idempotentAspect(IdempotentSupport idempotentSupport) {
        return new IdempotentAspect(idempotentSupport);
    }

}