package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 文件管理模块配置属性
 * <p>
 * 用于配置文件管理模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.filemanager")
public class FileManagerProperties {

    /**
     * 是否启用文件管理模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 文件上传是否启用，默认true
     */
    private boolean uploadEnabled = true;

    /**
     * 文件下载是否启用，默认true
     */
    private boolean downloadEnabled = true;

    /**
     * 文件预览是否启用，默认true
     */
    private boolean previewEnabled = true;

    /**
     * 附件管理是否启用，默认true
     */
    private boolean attachmentEnabled = true;

    /**
     * MinIO存储是否启用，默认true
     */
    private boolean minioEnabled = true;
}
