package org.flowengine.formtabledocument.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 表格文档管理模块配置属性
 * <p>
 * 用于配置表格文档管理模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@Data
@ConfigurationProperties(prefix = "flowengine.formtabledocument")
public class FormtabledocumentProperties {

    /**
     * 是否启用表格文档模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 表格管理是否启用，默认true
     */
    private boolean tableEnabled = true;

    /**
     * 文档管理是否启用，默认true
     */
    private boolean documentEnabled = true;

    /**
     * 导入导出是否启用，默认true
     */
    private boolean importExportEnabled = true;
}
