package org.flowengine.common.idempotent.config;

import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.common.idempotent.aspectj.IdempotentAspect;
import org.flowengine.common.idempotent.aspectj.RepeatSubmitAspect;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 幂等装配测试。
 *
 * <p>锁的是「切面到底有没有进容器」这件事。用 /actuator/beans 看不到答案——
 * 实测该端点不列出 {@code @Aspect} bean（连改动前就存在的 rateLimiterAspect、logAspect
 * 都不在 1880 个 bean 里），拿它当判据会把「探针不可用」误读成「功能没生效」。
 * 这里用 ApplicationContextRunner 直接把配置跑起来断言 bean 存在性。
 *
 * <p>为什么必须断言存在：{@code IdempotentAspect} 挂了条件，条件写错时应用照常启动、
 * 接口照常返回，只有 {@code @Idempotent} 静默失效——重复提交不再被拦，
 * 而这是当初引入幂等的唯一目的。静默失效比报错危险得多。
 */
@Tag("dev")
@Tag("local")
class IdempotentConfigTest {

    // @AutoConfiguration 的条件（含 OnSingleCandidate / OnProperty）要在自动配置阶段求值，
    // 直接 whenUserConfiguration 注册会绕过该阶段，测出来的结论与真实启动不一致。
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(IdempotentConfig.class));

    @Configuration(proxyBeanMethods = false)
    static class RedissonAvailable {

        @Bean
        RedissonClient redissonClient() {
            return mock(RedissonClient.class);
        }
    }

    @Test
    void registersBothAspectsWhenRedissonPresent() {
        runner.withUserConfiguration(RedissonAvailable.class).run(ctx -> assertThat(ctx)
                .hasSingleBean(IdempotentSupport.class)
                .hasSingleBean(IdempotentAspect.class)
                .hasSingleBean(RepeatSubmitAspect.class));
    }

    /**
     * 没有 Redisson 时应当安静地不装幂等 bean，而不是让应用起不来——
     * 精简部署（只做若依后台、不接 Redis）属于受支持形态。
     */
    @Test
    void staysAbsentWithoutRedisson() {
        runner.run(ctx -> assertThat(ctx)
                .doesNotHaveBean(IdempotentSupport.class)
                .doesNotHaveBean(IdempotentAspect.class)
                .hasNotFailed());
    }

    /** kill switch：排障时要能单独关掉注解式幂等，而不影响其他编程式用法。 */
    @Test
    void aspectCanBeSwitchedOff() {
        runner.withUserConfiguration(RedissonAvailable.class)
                .withPropertyValues("flowengine.idempotent.aspect-enabled=false")
                .run(ctx -> assertThat(ctx)
                        .hasSingleBean(IdempotentSupport.class)
                        .doesNotHaveBean(IdempotentAspect.class));
    }
}