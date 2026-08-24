package org.flowengine.monitor.infrastructure.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * FlowEngine 监控基础设施层配置
 *
 * @author 陈伟华
 */
@Configuration
@ComponentScan(basePackages = "org.flowengine.monitor.infrastructure")
public class MonitorInfrastructureAutoConfiguration {
}
