package org.flowengine.infrastructure.config.oa;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OA 菜单相关 HTTP 接口开关（由 {@link FlowEngineOaAutoConfiguration} 注册）。
 *
 * <p>迁移自 flowengine-api 模块，遵循 DDD 架构分层规范：
 * 配置属性类属于 Infrastructure 层，不应放在 API 层。
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.oa")
public class InfrastructureOaProperties {

    /**
     * 为 false 时不注册 {@code /oa/menu/**} 相关 Controller（不影响应用层与扩展接口）。
     */
    private boolean enabled = true;
}
