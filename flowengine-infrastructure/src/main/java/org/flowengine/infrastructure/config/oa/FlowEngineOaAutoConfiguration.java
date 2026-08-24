package org.flowengine.infrastructure.config.oa;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * FlowEngine OA 菜单模块在 Spring Boot 中的配置入口（属性绑定、后续可扩展 Bean 注册）。
 *
 * <p>迁移自 flowengine-api 模块，遵循 DDD 架构分层规范：
 * 配置类属于 Infrastructure 层，不应放在 API 层。
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@AutoConfiguration
@EnableConfigurationProperties(InfrastructureOaProperties.class)
public class FlowEngineOaAutoConfiguration {
}
