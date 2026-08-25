package org.flowengine.dynamic.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 动态表单模块配置属性
 * <p>
 * 用于配置动态表单模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.dynamic")
public class DynamicProperties {

    /**
     * 是否启用动态表单模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 表单设计是否启用，默认true
     */
    private boolean designEnabled = true;

    /**
     * 表单数据是否启用，默认true
     */
    private boolean dataEnabled = true;

    /**
     * 表单权限是否启用，默认true
     */
    private boolean permissionEnabled = true;
}
