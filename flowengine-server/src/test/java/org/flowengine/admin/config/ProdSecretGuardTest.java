package org.flowengine.admin.config;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 密钥自检的启动策略契约：强制与否由 enforceSecrets 显式决定（dev 配置默认 false、
 * prod 默认 true），口令类靠环境变量判定。本类直接注入开关值验证判定逻辑，不依赖 profile 名。
 *
 * <p>{@code @Tag("local")} 不可省：根 pom 的 surefire 用 {@code <groups>${test.groups}</groups>}
 * （默认 {@code local,dev}）做 JUnit5 标签过滤，无标签的测试类会被整类过滤掉，表现为
 * “Tests run: 0 + BUILD SUCCESS” 的静默通过——本类此前正是这种状态，等于安全自检从未被验证过。
 */
@Tag("local")
class ProdSecretGuardTest {

    private static final String PUBLIC_JWT = "flowengine-dev-secret-key-2026-at-least-32-chars-long";
    private static final String STRONG_ACTUATOR = "strong-actuator-secret";
    private static final String STRONG_EMBED_TOKEN = "strong-workai-embed-token-secret";
    private static final String PUBLIC_EMBED_TOKEN = "flowengine-workai-embed-default-secret";

    private static ProdSecretGuard guard(MockEnvironment env, String profile, boolean enforce,
                                         String jwt, String preview, String oss, String onlyoffice) {
        return guard(env, profile, enforce, jwt, preview, oss, onlyoffice, STRONG_ACTUATOR);
    }

    private static ProdSecretGuard guard(MockEnvironment env, String profile, boolean enforce,
                                         String jwt, String preview, String oss, String onlyoffice,
                                         String actuatorPassword) {
        return guard(env, profile, enforce, jwt, preview, oss, onlyoffice, actuatorPassword,
                STRONG_EMBED_TOKEN);
    }

    private static ProdSecretGuard guard(MockEnvironment env, String profile, boolean enforce,
                                         String jwt, String preview, String oss, String onlyoffice,
                                         String actuatorPassword, String workaiEmbedTokenSecret) {
        ProdSecretGuard guard = new ProdSecretGuard(env);
        ReflectionTestUtils.setField(guard, "activeProfiles", profile);
        ReflectionTestUtils.setField(guard, "enforceSecrets", enforce);
        ReflectionTestUtils.setField(guard, "jwtSecretKey", jwt);
        ReflectionTestUtils.setField(guard, "previewTokenSecret", preview);
        ReflectionTestUtils.setField(guard, "ossAccessSecret", oss);
        ReflectionTestUtils.setField(guard, "onlyofficeJwtSecret", onlyoffice);
        ReflectionTestUtils.setField(guard, "actuatorPassword", actuatorPassword);
        ReflectionTestUtils.setField(guard, "workaiEmbedTokenSecret", workaiEmbedTokenSecret);
        return guard;
    }

    private static void inject(MockEnvironment env, String key, String value) {
        env.getPropertySources().addFirst(new MapPropertySource("test-" + key, Map.of(key, value)));
    }

    private static void injectAllSecrets(MockEnvironment env) {
        inject(env, "SPRING_DATASOURCE_PASSWORD", "strong-db-password");
        inject(env, "ACTUATOR_BASIC_PASSWORD", STRONG_ACTUATOR);
    }

    @Test
    void devProfileWithPublicDefaultsFailsFast() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "dev", true,
                PUBLIC_JWT, "flowengine-preview-local-dev-only",
                "flowengine-default-oss-secret", "flowengine-onlyoffice-jwt-default-secret");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("sa-token.jwt-secret-key"));
    }

    @Test
    void explicitDisabledOnlyLogsRegardlessOfProfile() {
        MockEnvironment env = new MockEnvironment();
        ProdSecretGuard guard = guard(env, "dev", false,
                PUBLIC_JWT, "flowengine-preview-local-dev-only",
                "flowengine-default-oss-secret", "flowengine-onlyoffice-jwt-default-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }

    @Test
    void prodWithoutDbPasswordEnvFailsFast() {
        MockEnvironment env = new MockEnvironment();
        inject(env, "ACTUATOR_BASIC_PASSWORD", STRONG_ACTUATOR);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("SPRING_DATASOURCE_PASSWORD"));
    }

    @Test
    void prodWithAllSecretsInjectedPasses() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret");

        assertDoesNotThrow(guard::checkProdSecrets);
    }

    @Test
    void prodOnlyofficeDefaultLiteralFailsFast() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret",
                "FlowEngine-OA-OnlyOffice-JWT-2026");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("flowengine.onlyoffice.jwt-secret"));
    }

    @Test
    void workaiEmbedTokenDefaultLiteralFailsFast() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret",
                STRONG_ACTUATOR, PUBLIC_EMBED_TOKEN);

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("flowengine.workai.embed-token-secret"));
        assertTrue(ex.getMessage().contains("WORKAI_AI_EMBED_SECRET"));
    }

    /**
     * 留空同样算违规：空密钥会让 HMAC 退化为任何人可算的常量签名。
     */
    @Test
    void workaiEmbedTokenBlankFailsFast() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret",
                STRONG_ACTUATOR, "   ");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("flowengine.workai.embed-token-secret"));
    }

    @Test
    void actuatorDefaultLiteralFailsFastEvenWhenEnvInjected() {
        MockEnvironment env = new MockEnvironment();
        injectAllSecrets(env);
        ProdSecretGuard guard = guard(env, "prod", true,
                "strong-jwt-secret", "strong-preview-secret", "strong-oss-secret", "strong-onlyoffice-secret",
                "flowengine-actuator-local-dev-only");

        IllegalStateException ex = assertThrows(IllegalStateException.class, guard::checkProdSecrets);
        assertTrue(ex.getMessage().contains("ACTUATOR_BASIC_PASSWORD"));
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
