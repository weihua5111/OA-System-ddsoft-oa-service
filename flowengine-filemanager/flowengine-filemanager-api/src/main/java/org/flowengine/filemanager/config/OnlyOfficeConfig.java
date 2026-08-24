package org.flowengine.filemanager.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 20260405-OnlyOffice 配置启用类
 * <p>
 * 配置开关：flowengine.filemanager.onlyoffice.enabled（默认true）
 */
@AutoConfiguration
@EnableConfigurationProperties(OnlyOfficeProperties.class)
public class OnlyOfficeConfig {
}
