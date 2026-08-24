package org.flowengine.form.application.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 表单应用层自动配置。
 */
@AutoConfiguration
@ConditionalOnProperty(
    prefix = "flowengine.form",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class FormApplicationAutoConfiguration {
}
