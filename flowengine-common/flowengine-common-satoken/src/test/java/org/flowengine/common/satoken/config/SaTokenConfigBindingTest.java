package org.flowengine.common.satoken.config;

import cn.dev33.satoken.config.SaTokenConfig;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.BindResult;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * sa-token 配置绑定测试
 * <p>
 * 回归点：SaManager 必须拿到配置里的 token-name / token-prefix / is-read-cookie，
 * 否则前端发的 Authorization: Bearer 会被判定为未登录。
 */
@Tag("dev")
class SaTokenConfigBindingTest {

    /**
     * 未绑定时只剩框架默认值：token 名 satoken、cookie 鉴权打开。
     * 线上曾经就是这样——yml 配置整体没生效，接口只认 Satoken 头与 cookie。
     */
    @Test
    void unboundConfigKeepsFrameworkDefault() {
        SaTokenConfig config = new SaTokenConfig();
        assertEquals("satoken", config.getTokenName());
        assertEquals(Boolean.TRUE, config.getIsReadCookie());
    }

    /**
     * 绑定时以目标实例的属性为准，yml 中 SaTokenConfig 不认识的键（如 excludes）不应导致失败
     */
    @Test
    void binderAppliesConfiguredValues() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("sa-token.token-name", "Authorization");
        properties.put("sa-token.token-prefix", "Bearer");
        properties.put("sa-token.is-read-cookie", "false");
        properties.put("sa-token.timeout", "7200");
        properties.put("sa-token.excludes[0]", "/auth/*");

        Binder binder = new Binder(new MapConfigurationPropertySource(properties));
        SaTokenConfig config = new SaTokenConfig();
        BindResult<SaTokenConfig> result = binder.bind("sa-token", Bindable.ofInstance(config));

        assertTrue(result.isBound());
        assertEquals("Authorization", config.getTokenName());
        assertEquals("Bearer", config.getTokenPrefix());
        assertEquals(Boolean.FALSE, config.getIsReadCookie());
        assertEquals(7200L, config.getTimeout());
    }
}
