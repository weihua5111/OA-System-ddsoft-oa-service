package org.flowengine.configuration.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 系统配置模块配置属性
 * <p>
 * 用于配置系统配置模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.configuration")
public class ConfigurationModuleProperties {

    /**
     * 是否启用系统配置模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 参数配置是否启用，默认true
     */
    private boolean paramEnabled = true;

    /**
     * 字典配置是否启用，默认true
     */
    private boolean dictEnabled = true;
}
