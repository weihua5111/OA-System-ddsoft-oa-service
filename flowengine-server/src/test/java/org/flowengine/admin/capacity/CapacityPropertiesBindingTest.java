package org.flowengine.admin.capacity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.env.PropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 契约测试：application-prod.yml 中的 {@code flowengine.capacity} 配置块必须能完整绑定到
 * {@link CapacityProperties}（kebab-case 字段名、列表项、占位符默认值全部生效）。
 */
@Tag("dev")
@Tag("local")
class CapacityPropertiesBindingTest {

    @Test
    void prodYamlBindsToCapacityProperties() throws Exception {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("prod", new ClassPathResource("application-prod.yml"));
        StandardEnvironment env = new StandardEnvironment();
        sources.forEach(s -> env.getPropertySources().addLast(s));
        ConfigurationPropertySources.attach(env);

        CapacityProperties props = Binder.get(env)
                .bind("flowengine.capacity", Bindable.of(CapacityProperties.class))
                .orElseThrow(() -> new AssertionError("application-prod.yml 缺少 flowengine.capacity 配置块"));

        assertTrue(props.isEnabled());
        assertEquals(32, props.getMinLimit());
        assertEquals(800, props.getMaxLimit());
        assertEquals(300, props.getTargetLatencyMs());
        assertEquals(0.7, props.getDecreaseFactor());
        assertEquals(0.02, props.getIncreaseRatio());
        assertEquals(5, props.getWindowSeconds());
        assertEquals(20, props.getMinSamples());
        assertEquals(0.02, props.getMaxErrorRate());
        assertEquals(10000, props.getOnlineReportIntervalMs());
        assertEquals(300, props.getOnlineWindowSeconds());
        assertEquals(60, props.getActiveWindowSeconds());
        assertEquals(35, props.getNodeTtlSeconds());
        assertEquals("oa:capacity:", props.getRedisKeyPrefix());
        assertEquals(120, props.getUserCacheIdleSeconds());
        assertFalse(props.getExcludePaths().isEmpty(), "未在 yml 覆盖时必须保留代码默认排除路径");

        assertEquals(4, props.getTiers().size());
        CapacityProperties.Tier t0 = props.getTiers().get(0);
        assertEquals(0, t0.getOnlineThreshold());
        assertEquals(800, t0.getMaxInFlight());
        assertEquals(16, t0.getPerUserConcurrency());
        assertEquals(20.0, t0.getPerUserRatePerSecond());

        CapacityProperties.Tier t3 = props.getTiers().get(3);
        assertEquals(30000, t3.getOnlineThreshold());
        assertEquals(500, t3.getMaxInFlight());
        assertEquals(2, t3.getPerUserConcurrency());
        assertEquals(4.0, t3.getPerUserRatePerSecond());
    }
}