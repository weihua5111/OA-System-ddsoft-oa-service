package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 20260405-PDF转换配置类
 * 用于配置PDF转换服务相关参数
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.pdf")
public class PdfProperties {

    /**
     * 是否启用PDF转换服务
     */
    private boolean enabled = true;

    /**
     * PDF缓存目录
     */
    private String cachePath = "/tmp/pdf-cache";

    /**
     * PDF图片缓存目录
     */
    private String imageCachePath = "/tmp/pdf-images";

    /**
     * 缓存有效期(分钟)
     * 默认 30 分钟
     */
    private long cacheExpireMinutes = 30;

    /**
     * 最大文件大小(字节)
     * 默认 100MB
     */
    private long maxFileSize = 100 * 1024 * 1024;

    /**
     * 缩略图宽度
     */
    private int thumbnailWidth = 200;

    /**
     * 缩略图高度
     */
    private int thumbnailHeight = 280;

    /**
     * 图片质量(1-100)
     */
    private int imageQuality = 90;

    /**
     * 图片格式: png/jpeg
     */
    private String imageFormat = "png";

    /**
     * 是否启用水印
     */
    private boolean watermarkEnabled = false;

    /**
     * 水印文本
     */
    private String watermarkText = "预览文档";

    /**
     * 水印透明度(0-1)
     */
    private float watermarkOpacity = 0.3f;

    /**
     * 水印字体大小
     */
    private int watermarkFontSize = 20;

    /**
     * 支持转换的源文件扩展名
     */
    private String supportedExtensions = "doc|docx|xls|xlsx|ppt|pptx|docm|xlsm|pptm|rtf|odt|ods|odp|csv|txt|wps|wpt|et|ett|dps|dpt";

    /**
     * 是否使用MinIO存储
     */
    private boolean useMinio = false;

    /**
     * MinIO存储桶名
     */
    private String minioBucket = "pdf-cache";

    /**
     * MinIO访问路径前缀
     */
    private String minioPrefix = "pdf/";

    /**
     * PDF.js viewer路径
     */
    private String pdfJsPath = "/pdfjs/web/viewer.html";

    /**
     * 获取支持的文件扩展名数组
     */
    public String[] getSupportedExtensionsArray() {
        return supportedExtensions.split("\\|");
    }

    /**
     * 判断扩展名是否支持转换
     */
    public boolean isSupported(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        return supportedExtensions.contains(ext.toLowerCase());
    }
}
