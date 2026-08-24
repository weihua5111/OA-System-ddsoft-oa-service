package org.flowengine.infrastructure.form.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

/**
 * 20260328-陈伟华-表单设计模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.form.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@AutoConfiguration
@EnableConfigurationProperties(FormProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.form",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
@ComponentScan(basePackages = {
        "org.flowengine.web.form",
        "org.flowengine.application.form",
        "org.flowengine.infrastructure.form"
})
public class FormAutoConfiguration {

}
