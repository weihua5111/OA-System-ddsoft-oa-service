package org.flowengine.filemanager.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 双引擎路由配置的注册类。
 *
 * <p>本包处于 FileManagerAutoConfiguration 的 @ComponentScan("org.flowengine.filemanager")
 * 范围内，沿用与 OnlyOfficeConfig 相同的注册方式：配置类只挂
 * @EnableConfigurationProperties，避免属性类被双注册导致启动失败。</p>
 */
@Configuration
@EnableConfigurationProperties(OfficeEngineProperties.class)
public class OfficeEngineConfig {
}
