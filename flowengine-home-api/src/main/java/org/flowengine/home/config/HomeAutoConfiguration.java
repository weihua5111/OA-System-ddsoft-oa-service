package org.flowengine.home.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 首页模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.home.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@AutoConfiguration
@EnableConfigurationProperties(HomeProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.home",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class HomeAutoConfiguration {

}
