package org.flowengine.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 业务配置属性
 * <p>
 * 迁移自 flowengine-api 模块，遵循 DDD 架构分层规范：
 * 配置属性类属于 Infrastructure 层，不应放在 API 层。
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.business")
public class InfrastructureBusinessProperties {

    /**
     * 是否启用业务模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 业务审核是否启用，默认true
     */
    private boolean auditEnabled = true;

    /**
     * 业务配置是否启用，默认true
     */
    private boolean configEnabled = true;

    /**
     * 业务统计是否启用，默认true
     */
    private boolean statisticsEnabled = true;

    /**
     * 监控模块是否启用，默认true
     */
    private boolean monitorEnabled = true;
}
