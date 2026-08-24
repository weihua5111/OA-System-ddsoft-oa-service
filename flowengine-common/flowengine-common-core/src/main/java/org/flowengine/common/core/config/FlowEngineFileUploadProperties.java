package org.flowengine.common.core.config;

import lombok.Data;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * FlowEngine 文件上传配置
 *
 * <p>提供文件上传相关的配置项，支持通过 application.yml 配置
 *
 * <p>配置示例 (application.yml):
 * <pre>
 * flowengine:
 *   file:
 *     upload:
 *       # 上传文件存放路径（项目部署根目录下的 flowengine 子目录）
 *       base-path: ${user.dir}/uploads/
 *       # 单个文件最大大小
 *       max-file-size: 100MB
 *       # 请求最大大小
 *       max-request-size: 200MB
 *       # 允许访问的文件路径前缀
 *       static-prefix: /uploads/
 * </pre>
 *
 * @author 陈伟华
 */
@Data
@ConfigurationProperties(prefix = "flowengine.file.upload")
public class FlowEngineFileUploadProperties {

    /** 上传文件存放路径 */
    private String basePath = "${user.dir}/uploads/";

    /** 单个文件最大大小，默认 100MB */
    private String maxFileSize = "100MB";

    /** 请求最大大小，默认 200MB */
    private String maxRequestSize = "200MB";

    /** 允许访问的文件路径前缀 */
    private String staticPrefix = "/uploads/";

    /**
     * 初始化配置
     * 将配置值设置到 FlowEngineFileUploadUtils 静态字段
     */
    public void init() {
        // 处理 basePath
        String actualBasePath = basePath;
        // 支持 ${user.dir} 变量
        if (actualBasePath.contains("${user.dir}")) {
            actualBasePath = actualBasePath.replace("${user.dir}", System.getProperty("user.dir"));
        }
        FlowEngineFileUploadUtils.setBasePath(actualBasePath);

        // 处理文件大小
        FlowEngineFileUploadUtils.setMaxFileSize(parseSize(maxFileSize));
        FlowEngineFileUploadUtils.setMaxRequestSize(parseSize(maxRequestSize));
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
