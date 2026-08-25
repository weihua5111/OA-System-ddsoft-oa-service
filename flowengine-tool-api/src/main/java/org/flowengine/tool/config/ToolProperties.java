package org.flowengine.tool.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 工具模块配置属性
 * <p>
 * 用于配置工具模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@Data
@ConfigurationProperties(prefix = "flowengine.tool")
public class ToolProperties {

    /**
     * 是否启用工具模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 选项卡设置是否启用，默认true
     */
    private boolean tabSettingsEnabled = true;

    /**
     * 二维码生成是否启用，默认true
     */
    private boolean qrCodeEnabled = true;

    /**
     * 足迹记录是否启用，默认true
     */
    private boolean footprintEnabled = true;

    /**
     * 目录管理是否启用，默认true
     */
    private boolean catalogEnabled = true;

    /**
     * 弹窗管理是否启用，默认true
     */
    private boolean popupEnabled = true;

    /**
     * 悬浮框是否启用，默认true
     */
    private boolean floatingBoxEnabled = true;
}
