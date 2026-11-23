package org.flowengine.admin.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;





















// MockEnvironment 在 spring-test 的 org.springframework.mock.env 包里，不在 core.env
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密钥自检的启动策略契约：dev 只告警，prod 默认 fail-fast，口令类靠环境变量判定。
 */
class ProdSecretGuardTest {

    private static final String PUBLIC_JWT = "flowengine-dev-secret-key-2026-at-least-32-chars-long";

    private static ProdSecretGuard guard(MockEnvironment env, String profile, boolean strict,
                                         String jwt, String preview, String oss, String onlyoffice) {
        ProdSecretGuard guard = new ProdSecretGuard(env);
        ReflectionTestUtils.setField(guard, "activeProfiles", profile);
        ReflectionTestUtils.setField(guard, "strictProdSecrets", strict);
        ReflectionTestUtils.setField(guard, "jwtSecretKey", jwt);
        ReflectionTestUtils.setField(guard, "previewTokenSecret", preview);
        ReflectionTestUtils.setField(guard, "ossAccessSecret", oss);
        ReflectionTestUtils.setField(guard, "onlyofficeJwtSecret", onlyoffice);
        return guard;
    }

    private static void inject(MockEnvironment env, String key, String value) {
        env.getPropertySources().addFirst(new MapPropertySource("test-" + key, Map.of(key, value)));
    }

    @Test
    void devProfileWithPublicDefaultsOnlyWarns() {
        MockEnvironment env = new MockEnvironment();
        ProdSecretGuard guard = guard(env, "dev", true,
                PUBLIC_JWT, "flowengine-preview-local-dev-only",
                "flowengine-default-oss-secret", "flowengine-onlyoffice-jwt-default-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }

    @Test
    void prodWithoutDbPasswordEnvFailsFast() {
        MockEnvironment env = new MockEnvironment();
        inject(env, "ACTUATOR_BASIC_PASSWORD", "strong-actuator-secret");
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("SPRING_DATASOURCE_PASSWORD"));
    }

    @Test
    void prodWithAllSecretsInjectedPasses() {
        MockEnvironment env = new MockEnvironment();
        inject(env, "SPRING_DATASOURCE_PASSWORD", "strong-db-password");
        inject(env, "ACTUATOR_BASIC_PASSWORD", "strong-actuator-secret");
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }

    @Test
    void strictFalseDemoModeOnlyLogs() {
        MockEnvironment env = new MockEnvironment();
        ProdSecretGuard guard = guard(env, "prod", false,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }

    /**
     * 口令类不再硬编码任何默认值：即便配置里的旧占位字面量再次变化，自检也不会漏报。
     */
    @Test
    void legacyDefaultPasswordLiteralDoesNotMatter() {
        MockEnvironment env = new MockEnvironment();
        inject(env, "SPRING_DATASOURCE_PASSWORD", "any-injected-value");
        inject(env, "SPRING_BOOT_ADMIN_PASSWORD", "any-injected-value");
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }
}
