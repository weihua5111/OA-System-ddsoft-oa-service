package org.flowengine.admin.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 管理模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.admin.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
@AutoConfiguration
@EnableConfigurationProperties(AdminProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.admin",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class AdminAutoConfiguration {

}
