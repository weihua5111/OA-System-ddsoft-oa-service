package org.flowengine.oaproject.application.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * FlowEngine OA项目管理 Application 层自动配置。
 *
 * <p>配置项前缀：flowengine.oaproject
 *
 * <p>此模块为 DDD Application 层，不包含 Spring Boot 启动逻辑。
 * 所有 Bean 通过自动配置参与装配，可通过模块开关统一启停。
 *
 * @author 陈伟华
 */
@Slf4j
@AutoConfiguration
@ConfigurationPropertiesScan("org.flowengine.oaproject.application.config")
@ConditionalOnProperty(
    prefix = "flowengine.oaproject",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class OaprojectApplicationAutoConfiguration {

    // 20260413-AI优化：新建 Application 模块，Spring Bean 由 API 层 AutoConfiguration 统一装配
}
