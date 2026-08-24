package org.flowengine.workflow.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;

/**
 * 工作流模块自动配置
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.workflow.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
@AutoConfiguration
@EnableConfigurationProperties(WorkflowProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.workflow",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
@ComponentScan(basePackages = "org.flowengine.workflow")
public class WorkflowAutoConfiguration {

}
