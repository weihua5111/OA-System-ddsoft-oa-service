package org.flowengine.home.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 首页模块配置属性
 * <p>
 * 用于配置首页模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.home")
public class HomeProperties {

    /**
     * 是否启用首页模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 首页统计是否启用，默认true
     */
    private boolean statisticsEnabled = true;

    /**
     * 快捷入口是否启用，默认true
     */
    private boolean shortcutEnabled = true;

    /**
     * 今日待办是否启用，默认true
     */
    private boolean todoEnabled = true;
}
