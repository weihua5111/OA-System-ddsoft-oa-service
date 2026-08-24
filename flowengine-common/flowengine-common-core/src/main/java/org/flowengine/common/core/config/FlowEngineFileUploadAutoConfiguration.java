package org.flowengine.common.core.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

/**
 * FlowEngine 文件上传配置初始化
 *
 * <p>在应用启动时初始化文件上传工具类的配置
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(FlowEngineFileUploadProperties.class)
public class FlowEngineFileUploadAutoConfiguration {

    private final FlowEngineFileUploadProperties fileUploadProperties;

    /**
     * 应用启动时初始化文件上传配置
     */
    @PostConstruct
    public void init() {
        // 处理文件大小配置
        FlowEngineFileUploadUtils.setMaxFileSize(parseSize(fileUploadProperties.getMaxFileSize()));
        FlowEngineFileUploadUtils.setMaxRequestSize(parseSize(fileUploadProperties.getMaxRequestSize()));

        // 同步 FileStorageUtils 的 basePath，确保上传和下载路径一致
        FlowEngineFileUploadUtils.syncBasePath();

        log.info("[FlowEngineFileUpload] 文件上传配置初始化完成");
        log.info("[FlowEngineFileUpload] 基础路径: {}", FlowEngineFileUploadUtils.getBasePath());
        log.info("[FlowEngineFileUpload] 最大文件大小: {}", fileUploadProperties.getMaxFileSize());
        log.info("[FlowEngineFileUpload] 最大请求大小: {}", fileUploadProperties.getMaxRequestSize());
    }

    /**
     * 解析大小字符串
     * 支持: 100MB, 200MB, 1GB, 1024KB 等格式
     */
    private long parseSize(String size) {
        if (size == null || size.isEmpty()) {
            return 100 * 1024 * 1024; // 默认 100MB
        }
        size = size.trim().toUpperCase();
        try {
            if (size.endsWith("MB")) {
                return Long.parseLong(size.replace("MB", "").trim()) * 1024 * 1024;
            } else if (size.endsWith("GB")) {
                return Long.parseLong(size.replace("GB", "").trim()) * 1024 * 1024 * 1024;
            } else if (size.endsWith("KB")) {
                return Long.parseLong(size.replace("KB", "").trim()) * 1024;
            } else if (size.endsWith("B")) {
                return Long.parseLong(size.replace("B", "").trim());
            } else {
                // 纯数字，视为字节
                return Long.parseLong(size);
            }
        } catch (NumberFormatException e) {
            return 100 * 1024 * 1024; // 默认 100MB
        }
    }
}
