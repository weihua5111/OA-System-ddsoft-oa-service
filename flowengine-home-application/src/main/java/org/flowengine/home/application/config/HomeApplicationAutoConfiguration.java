package org.flowengine.home.application.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 首页应用层自动配置。
 */
@AutoConfiguration
@ConditionalOnProperty(
    prefix = "flowengine.home",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class HomeApplicationAutoConfiguration {
}
