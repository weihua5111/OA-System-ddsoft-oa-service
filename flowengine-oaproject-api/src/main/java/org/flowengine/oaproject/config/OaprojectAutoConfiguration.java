package org.flowengine.oaproject.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;

/**
 * OA项目模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.oaproject.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-02
 */
@AutoConfiguration
@EnableConfigurationProperties(OaprojectProperties.class)
@ConditionalOnProperty(
    prefix = "flowengine.oaproject",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
@Import(OaprojectAutoConfiguration.ControllerConfig.class)
public class OaprojectAutoConfiguration {

    /**
     * Controller 配置
     */
    @org.springframework.context.annotation.Configuration
    @ComponentScan(basePackages = {
        "org.flowengine.oaproject.controller",
        "org.flowengine.oaproject.task.application.service",
        "org.flowengine.oaproject.meeting.application.service",
        "org.flowengine.oaproject.controller.project.service",
        "org.flowengine.oaproject.worklist.application.service"
    })
    static class ControllerConfig {
    }
}
