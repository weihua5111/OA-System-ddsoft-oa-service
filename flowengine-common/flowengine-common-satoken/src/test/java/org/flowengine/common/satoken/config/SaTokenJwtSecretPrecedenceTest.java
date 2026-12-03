package org.flowengine.common.satoken.config;

import cn.dev33.satoken.SaManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * T2 安全契约：JWT 密钥取值优先级链。
 * <p>
 * 优先级：SA_TOKEN_JWT_SECRET_KEY → SA_TOKEN_JWT_SECRET → sa-token.jwt-secret-key。
 * 关键边界：环境变量被设成空串时不能"回落"到较低优先级的值造成歧义，
 * 而是必须跳过空值取第一个非空；三者全空则 fail-fast（见 SaTokenJwtSecretGuardTest）。
 */
@Tag("local")
class SaTokenJwtSecretPrecedenceTest {

    private static StandardEnvironment env(Map<String, Object> props) {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().addFirst(new MapPropertySource("test", props));
        environment.setActiveProfiles("prod");
        return environment;
    }

    private static String resolve(Map<String, Object> props) {
        new SaTokenConfig().getStpLogicJwt(env(props));
        return SaManager.getConfig().getJwtSecretKey();
    }

    @Test
    void firstNonBlankWins_overEnvAndYml() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("SA_TOKEN_JWT_SECRET_KEY", "key-priority-1-strong-secret-32chars");
        props.put("SA_TOKEN_JWT_SECRET", "key-priority-2-strong-secret-32chars");
        props.put("sa-token.jwt-secret-key", "key-priority-3-strong-secret-32chars");
        assertEquals("key-priority-1-strong-secret-32chars", resolve(props));
    }

    @Test
    void blankHighestPriority_fallsToNext() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("SA_TOKEN_JWT_SECRET_KEY", "   ");
        props.put("SA_TOKEN_JWT_SECRET", "key-priority-2-strong-secret-32chars");
        props.put("sa-token.jwt-secret-key", "key-priority-3-strong-secret-32chars");
        assertEquals("key-priority-2-strong-secret-32chars", resolve(props));
    }

    @Test
    void onlyYmlPresent_used() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("sa-token.jwt-secret-key", "key-priority-3-strong-secret-32chars");
        assertEquals("key-priority-3-strong-secret-32chars", resolve(props));
    }

    @Test
    void allBlank_failsFast() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("SA_TOKEN_JWT_SECRET_KEY", "");
        props.put("SA_TOKEN_JWT_SECRET", " ");
        props.put("sa-token.jwt-secret-key", "");
        assertThrows(IllegalStateException.class, () -> resolve(props));
    }
}
