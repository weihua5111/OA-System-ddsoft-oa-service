package org.flowengine.filemanager.application.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * kkFileView配置属性类
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：管理kkFileView预览服务的配置参数
 */
@Data
@Component
@ConfigurationProperties(prefix = "kkfileview")
public class KkFileViewProperties {

    /**
     * 是否启用kkFileView
     */
    private boolean enabled = true;

    /**
     * 是否自动启动kkFileView进程
     * true: 主项目启动时自动启动kkFileView，关闭时自动关闭
     * false: kkFileView需要手动启动
     */
    private boolean autoStart = false;

    /**
     * kkFileView服务地址
     */
    private String serverUrl = "http://localhost:8012";

    /**
     * 是否启用缓存
     */
    private boolean cacheEnabled = true;

    /**
     * 缓存目录
     */
    private String cacheDir = "/tmp/flowengine/kkfileview";

    /**
     * 缓存过期天数
     */
    private int cacheExpireDays = 7;

    /**
     * 交给 kkFileView 的 URL 主机白名单。
     * 为空时只接受服务器本地文件路径，避免可控的文件地址形成 SSRF 转发链。
     */
    private List<String> allowedHosts = List.of();

    /**
     * 是否允许白名单主机使用内网 / 环回地址。默认拒绝。
     */
    private boolean allowInternalHosts = false;

    /**
     * 允许交给 kkFileView 的本地根目录。为空时不限制路径。
     */
    private List<String> allowedLocalRoots = List.of();

    /**
     * 转换配置
     */
    private ConvertConfig convert = new ConvertConfig();

    /**
     * 负载控制配置
     */
    private LoadControlConfig loadControl = new LoadControlConfig();

    /**
     * 预览配置
     */
    private PreviewConfig preview = new PreviewConfig();

    /**
     * 支持的文件格式
     */
    private List<String> supportedFormats = List.of(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", 
        "txt", "jpg", "jpeg", "png", "gif", "bmp"
    );

    /**
     * 转换配置
     */
    @Data
    public static class ConvertConfig {
        /**
         * 最大转换文件大小（字节）
         */
        private long maxFileSize = 52428800L; // 50MB

        /**
         * PDF最大转换页数
         */
        private int maxPages = 20;

        /**
         * 转换超时时间（毫秒）
         */
        private long timeout = 60000L;
    }

    /**
     * 负载控制配置
     */
    @Data
    public static class LoadControlConfig {
        /**
         * 是否启用负载控制
         */
        private boolean enabled = true;

        /**
         * CPU使用率阈值（%）
         */
        private int cpuThreshold = 60;

        /**
         * 内存使用率阈值（%）
         */
        private int memoryThreshold = 70;

        /**
         * 队列长度阈值
         */
        private int queueThreshold = 5;

        /**
         * 立即转换文件大小阈值（字节）
         */
        private long immediateFileSize = 10485760L; // 10MB
    }

    /**
     * 预览配置
     */
    @Data
    public static class PreviewConfig {
        /**
         * 在线预览最大文件大小（字节）。
         * 超过后接口返回 download，不走 kk / 前端在线渲染。
         * 默认 50MB。
         */
        private long maxFileSize = 52428800L;
    }
}
