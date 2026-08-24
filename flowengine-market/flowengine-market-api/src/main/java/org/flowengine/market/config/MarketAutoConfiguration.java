package org.flowengine.market.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 招投标 + 市场 + 培训 + 图书馆 + 问答 + 百科模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.market.enabled=false 可禁用此模块</li>
 *   <li>默认禁用 (matchIfMissing=false)，需设置 flowengine.market.enabled=true 启用</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@AutoConfiguration
@EnableConfigurationProperties(MarketProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.market",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = false
)
public class MarketAutoConfiguration {

}
