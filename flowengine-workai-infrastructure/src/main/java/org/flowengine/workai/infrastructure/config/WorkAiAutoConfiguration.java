package org.flowengine.workai.infrastructure.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 把 {@link WorkAiProperties} 注册成可注入的配置 Bean。
 *
 * <p>没有走 spring.factories 式的自动装配：本模块是平台内的业务模块，
 * 由 DromaraApplication 的 {@code scanBasePackages = "org.flowengine"} 直接扫到，
 * 少一层 META-INF 声明就少一处「改了包名忘记同步」的隐患。
 */
@Configuration
@EnableConfigurationProperties(WorkAiProperties.class)
public class WorkAiAutoConfiguration {
}
