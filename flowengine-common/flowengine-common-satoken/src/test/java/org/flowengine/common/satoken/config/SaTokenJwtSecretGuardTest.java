package org.flowengine.common.satoken.config;

import cn.dev33.satoken.SaManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 20261113-chenweihua（oa-web 安全审计 E1）：JWT 密钥守卫回归。
 * <p>
 * 契约：空密钥 fail-fast；已公开的 dev 默认密钥仅限 dev profile；
 * 自定义密钥任意 profile 放行。防止「生产误用 dev 配置 → 任意 loginId 伪造」。
 */
@Tag("dev")
class SaTokenJwtSecretGuardTest {

    private static final String PUBLIC_DEV_SECRET = "flowengine-dev-secret-key-2026-at-least-32-chars-long";

    /** 隔离系统属性/环境变量，避免宿主机 SA_TOKEN_JWT_SECRET_KEY 干扰断言 */
    private static StandardEnvironment isolatedEnv(String secret, String profile) {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addFirst(new MapPropertySource("test", Map.of("sa-token.jwt-secret-key", secret)));
        env.setActiveProfiles(profile);
        return env;
    }

    @Test
    void emptySecret_failsFast() {
        var config = new SaTokenConfig();
        assertThrows(IllegalStateException.class, () -> config.getStpLogicJwt(isolatedEnv("", "prod")));
    }

    @Test
    void publicDevSecret_nonDevProfile_failsFast() {
        var config = new SaTokenConfig();
        assertThrows(IllegalStateException.class,
                () -> config.getStpLogicJwt(isolatedEnv(PUBLIC_DEV_SECRET, "prod")));
    }

    @Test
    void publicDevSecret_devProfile_allowed() {
        var config = new SaTokenConfig();
        config.getStpLogicJwt(isolatedEnv(PUBLIC_DEV_SECRET, "dev"));
        assertEquals(PUBLIC_DEV_SECRET, SaManager.getConfig().getJwtSecretKey());
    }

    @Test
    void customSecret_anyProfile_allowed() {
        var config = new SaTokenConfig();
        config.getStpLogicJwt(isolatedEnv("a-strong-random-secret-of-at-least-32-chars!!", "prod"));
        assertEquals("a-strong-random-secret-of-at-least-32-chars!!", SaManager.getConfig().getJwtSecretKey());
    }
}