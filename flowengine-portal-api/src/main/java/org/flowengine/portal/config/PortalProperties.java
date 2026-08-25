package org.flowengine.portal.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 门户扩展模块配置属性
 * <p>
 * 用于配置门户扩展模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@Data
@ConfigurationProperties(prefix = "flowengine.portal")
public class PortalProperties {

    /**
     * 是否启用门户模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 通知公告是否启用，默认true
     */
    private boolean noticeEnabled = true;

    /**
     * 登录页配置是否启用，默认true
     */
    private boolean loginConfigEnabled = true;

    /**
     * 图标选择器是否启用，默认true
     */
    private boolean iconSelectorEnabled = true;

    /**
     * 主题管理是否启用，默认true
     */
    private boolean themeEnabled = true;
}
