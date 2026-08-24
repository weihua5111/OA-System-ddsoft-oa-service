package org.flowengine.adapter.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 适配器层自动配置类。
 *
 * <p>当 `flowengine-adapter` 作为独立 starter 引入时，用于自动注册适配器相关 Bean。
 *
 * <p>模块开关：`flowengine.adapter.enabled=false` 可整体禁用适配器层自动装配。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@AutoConfiguration
@ConfigurationPropertiesScan
@ConditionalOnProperty(
    prefix = "flowengine.adapter",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class AdapterAutoConfiguration {
    // 配置类会被自动扫描，注册相关 Bean
}
