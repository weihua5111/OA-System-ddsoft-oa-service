package org.flowengine.market.application.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * ??????????
 */
@AutoConfiguration
@ConditionalOnProperty(
    prefix = "flowengine.market",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class MarketApplicationAutoConfiguration {
}
