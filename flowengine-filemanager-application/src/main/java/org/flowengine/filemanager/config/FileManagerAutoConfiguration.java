package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;

/**
 * 文件管理模块自动配置
 *
 * <p>可选加载配置：
 * <ul>
 *   <li>设置 flowengine.filemanager.enabled=false 可禁用此模块</li>
 *   <li>默认启用 (matchIfMissing=true)</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(FileManagerProperties.class)
@ComponentScan("org.flowengine.filemanager")
@ConditionalOnProperty(
    prefix = "flowengine.filemanager",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class FileManagerAutoConfiguration {

    public FileManagerAutoConfiguration() {
        log.info("===========================================");
        log.info("FileManagerAutoConfiguration 已加载");
        log.info("开始扫描 org.flowengine.filemanager 包");
        log.info("===========================================");
    }

}
