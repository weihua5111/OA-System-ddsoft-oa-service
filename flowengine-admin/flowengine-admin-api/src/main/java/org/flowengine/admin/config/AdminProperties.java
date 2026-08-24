package org.flowengine.admin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 管理模块配置属性
 * <p>
 * 用于配置管理模块的启动状态和相关参数
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
@Data
@ConfigurationProperties(prefix = "flowengine.admin")
public class AdminProperties {

    /**
     * 是否启用管理模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 看板管理是否启用，默认true
     */
    private boolean dashboardEnabled = true;

    /**
     * 应用市场设置是否启用，默认true
     */
    private boolean appMarketEnabled = true;

    /**
     * 定时消息是否启用，默认true
     */
    private boolean scheduledMessageEnabled = true;

    /**
     * 区域管理是否启用，默认true
     */
    private boolean areaEnabled = true;

    /**
     * 字典管理是否启用，默认true
     */
    private boolean dictEnabled = true;

    /**
     * 配置管理是否启用，默认true
     */
    private boolean configEnabled = true;
}
