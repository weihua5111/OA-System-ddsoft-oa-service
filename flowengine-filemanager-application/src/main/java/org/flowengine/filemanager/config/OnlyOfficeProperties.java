package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 20260405-OnlyOffice 配置类
 * 用于配置 OnlyOffice Document Server 连接信息
 *
 * <p><b>20261017-修复启动失败</b>：本类原先同时标注了 {@code @Component}，
 * 而 {@link OnlyOfficeConfig} 上又有 {@code @EnableConfigurationProperties(OnlyOfficeProperties.class)}，
 * 导致同一个类型被注册成<b>两个</b> Bean，应用启动直接失败：
 * <pre>
 * Parameter 0 of constructor in org.flowengine.filemanager.config.OnlyOfficeConfig
 * required a single bean, but 2 were found:
 *   - onlyOfficeProperties: defined in file [.../OnlyOfficeProperties.class]
 *   - flowengine.onlyoffice-org.flowengine.filemanager.config.OnlyOfficeProperties: defined in unknown location
 * </pre>
 * 两个 Bean 名的来源正好对应两条注册路径：组件扫描用「首字母小写的类名」，
 * 而 {@code @EnableConfigurationProperties} 用「配置前缀 + "-" + 类全名」，
 * 所以报错里第二个名字是 {@code flowengine.onlyoffice-} 开头。
 *
 * <p><b>修法</b>：去掉 {@code @Component}，只保留 {@code @ConfigurationProperties}，
 * 由 {@link OnlyOfficeConfig} 的 {@code @EnableConfigurationProperties} 统一注册。
 * 这是 Spring Boot 对配置类的标准写法——<b>{@code @ConfigurationProperties} 类
 * 绝不能同时加 {@code @Component}</b>，否则一旦有人再加 {@code @EnableConfigurationProperties}
 * 就会翻车。同类问题在本仓还有几处，已一并排查（见 {@code OnlyOfficeConfig} 注释）。
 */
@Data
@ConfigurationProperties(prefix = "flowengine.onlyoffice")
public class OnlyOfficeProperties {

    /**
     * 是否启用 OnlyOffice
     */
    private boolean enabled = true;

    /**
     * OnlyOffice Document Server API 地址
     * 示例: http://192.168.1.100:8080
     */
    private String apiUrl;

    /**
     * JWT 密钥，用于 OnlyOffice 安全认证
     */
    private String jwtSecret;

    /**
     * 20261018-chenweihua-新增：入站回调是否强制校验 JWT。
     *
     * <p>与 {@link #jwtSecret} 分开控制，是因为两件事的成立条件不同：
     * <ul>
     *   <li><b>出站签名</b>：后端连 DS 时签发 {@code config.token}，只要本端有密钥就能做，
     *       不依赖 DS 配置。</li>
     *   <li><b>入站校验</b>：DS 回调时是否回传 token，取决于 <b>DS 侧自己的 token 开关</b>。
     *       DS 没开的话回调体里根本没有 token 字段，后端无从校验。</li>
     * </ul>
     *
     * <p>因此这里默认 {@code false}：此时回调不做签名校验，集成照常工作。
     * 风险是回调可被已登录用户伪造（{@code status=2} + 任意 {@code url} →
     * 服务端回源下载落盘，即 SSRF → 任意文件写）。该回调路径不在安全白名单内，
     * 匿名用户打不到，登录用户可以。
     *
     * <p>要把这一条关掉，需要 Document Server 与本服务用同一个密钥并在 DS 侧打开 token，
     * 再把本项置为 {@code true}。只改一端会导致验签失败或全部回调被拒。
     */
    private boolean requireCallbackToken = false;

    /**
     * OnlyOffice 版本: community(社区版) / enterprise(企业版)
     */
    private String edition = "community";

    /**
     * 回调地址，回调地址
     * 示例: http://192.168.1.100:8080/fe/file/office/callback
     */
    private String callbackUrl;

    /**
     * 文件下载地址基础URL
     */
    private String fileDownloadUrl;

    /**
     * 支持编辑的文件扩展名
     */
    private String editedDocs = "docx|xlsx|pptx|doc|xls|ppt|rtf|txt|csv";

    /**
     * 支持查看的文件扩展名
     */
    private String viewedDocs = "pdf|djvu|xps|oxps";

    /**
     * 支持转换的文件扩展名
     */
    private String convertDocs = "doc|docm|dot|dotm|dotx|epub|xls|xlsm|xlsx|xlt|xltm|xltx|csv|ods|fods|fodp|fods|fodt|odp|ods|odt|ppt|pptm|pptx|vsd|vsdx|wv";

    /**
     * 文件最大上传大小(字节)
     * 默认 50MB
     */
    private long maxFileSize = 50 * 1024 * 1024;

    /**
     * JWT 存储有效期(秒)
     * 默认 1小时
     */
    private long tokenExpireSeconds = 3600;

    /**
     * 编辑锁有效期(秒)
     * 默认 10分钟
     */
    private long editLockExpireSeconds = 600;

    // ==================== 预览服务配置 ====================

    /**
     * 预览服务是否启用
     */
    private boolean previewEnabled = true;

    /**
     * 预览模式: conversion(转换) / embed(嵌入) / pdf(PDF预览)
     */
    private String previewMode = "conversion";

    /**
     * 转换API超时时间(毫秒)
     * 默认 60秒
     */
    private long conversionTimeoutMs = 60000;

    /**
     * PDF预览缓存目录
     */
    private String pdfCachePath = "/tmp/office-preview/pdf";

    /**
     * PDF预览缓存有效期(秒)
     * 默认 24小时
     */
    private long pdfCacheExpireSeconds = 86400;

    /**
     * 缩略图宽度
     * 默认 200px
     */
    private int thumbnailWidth = 200;

    /**
     * 缩略图高度
     * 默认 280px
     */
    private int thumbnailHeight = 280;

    /**
     * 是否启用PDF水印
     */
    private boolean pdfWatermarkEnabled = false;

    /**
     * PDF水印文字
     */
    private String pdfWatermarkText = "CONFIDENTIAL";

    /**
     * 转换队列最大长度
     * 默认 100
     */
    private int conversionQueueMaxSize = 100;

    /**
     * 异步转换线程池大小
     * 默认 4
     */
    private int conversionThreadPoolSize = 4;

    /**
     * 支持转换的输出格式
     */
    private String supportedOutputFormats = "pdf|html|png|jpg";

    /**
     * 获取编辑文件扩展名列表
     */
    public String[] getEditedDocsArray() {
        return editedDocs.split("\\|");
    }

    /**
     * 获取查看文件扩展名列表
     */
    public String[] getViewedDocsArray() {
        return viewedDocs.split("\\|");
    }

    /**
     * 获取转换文件扩展名列表
     */
    public String[] getConvertDocsArray() {
        return convertDocs.split("\\|");
    }

    /**
     * 判断扩展名是否支持编辑
     */
    public boolean isEditable(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        return editedDocs.contains(ext.toLowerCase());
    }

    /**
     * 判断扩展名是否支持查看
     */
    public boolean isViewable(String extension) {
        if (extension == null) return false;
        String ext = extension.startsWith(".") ? extension.substring(1) : extension;
        return viewedDocs.contains(ext.toLowerCase()) || editedDocs.contains(ext.toLowerCase());
    }

    // Lombok @Data 手动生成的 getter/setter
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    
    public String getApiUrl() { return apiUrl; }
    public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }
    
    public String getJwtSecret() { return jwtSecret; }
    public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
    
    public String getEdition() { return edition; }
    public void setEdition(String edition) { this.edition = edition; }
    
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    
    public String getFileDownloadUrl() { return fileDownloadUrl; }
    public void setFileDownloadUrl(String fileDownloadUrl) { this.fileDownloadUrl = fileDownloadUrl; }
    
    public String getEditedDocs() { return editedDocs; }
    public void setEditedDocs(String editedDocs) { this.editedDocs = editedDocs; }
    
    public String getViewedDocs() { return viewedDocs; }
    public void setViewedDocs(String viewedDocs) { this.viewedDocs = viewedDocs; }
    
    public String getConvertDocs() { return convertDocs; }
    public void setConvertDocs(String convertDocs) { this.convertDocs = convertDocs; }
    
    public long getMaxFileSize() { return maxFileSize; }
    public void setMaxFileSize(long maxFileSize) { this.maxFileSize = maxFileSize; }
    
    public long getTokenExpireSeconds() { return tokenExpireSeconds; }
    public void setTokenExpireSeconds(long tokenExpireSeconds) { this.tokenExpireSeconds = tokenExpireSeconds; }
    
    public long getEditLockExpireSeconds() { return editLockExpireSeconds; }
    public void setEditLockExpireSeconds(long editLockExpireSeconds) { this.editLockExpireSeconds = editLockExpireSeconds; }
    
    public boolean isPreviewEnabled() { return previewEnabled; }
    public void setPreviewEnabled(boolean previewEnabled) { this.previewEnabled = previewEnabled; }
    
    public String getPreviewMode() { return previewMode; }
    public void setPreviewMode(String previewMode) { this.previewMode = previewMode; }
    
    public long getConversionTimeoutMs() { return conversionTimeoutMs; }
    public void setConversionTimeoutMs(long conversionTimeoutMs) { this.conversionTimeoutMs = conversionTimeoutMs; }
    
    public String getPdfCachePath() { return pdfCachePath; }
    public void setPdfCachePath(String pdfCachePath) { this.pdfCachePath = pdfCachePath; }
    
    public long getPdfCacheExpireSeconds() { return pdfCacheExpireSeconds; }
    public void setPdfCacheExpireSeconds(long pdfCacheExpireSeconds) { this.pdfCacheExpireSeconds = pdfCacheExpireSeconds; }
    
    public int getThumbnailWidth() { return thumbnailWidth; }
    public void setThumbnailWidth(int thumbnailWidth) { this.thumbnailWidth = thumbnailWidth; }
    
    public int getThumbnailHeight() { return thumbnailHeight; }
    public void setThumbnailHeight(int thumbnailHeight) { this.thumbnailHeight = thumbnailHeight; }
    
    public boolean isPdfWatermarkEnabled() { return pdfWatermarkEnabled; }
    public void setPdfWatermarkEnabled(boolean pdfWatermarkEnabled) { this.pdfWatermarkEnabled = pdfWatermarkEnabled; }
    
    public String getPdfWatermarkText() { return pdfWatermarkText; }
    public void setPdfWatermarkText(String pdfWatermarkText) { this.pdfWatermarkText = pdfWatermarkText; }
    
    public int getConversionQueueMaxSize() { return conversionQueueMaxSize; }
    public void setConversionQueueMaxSize(int conversionQueueMaxSize) { this.conversionQueueMaxSize = conversionQueueMaxSize; }
    
    public int getConversionThreadPoolSize() { return conversionThreadPoolSize; }
    public void setConversionThreadPoolSize(int conversionThreadPoolSize) { this.conversionThreadPoolSize = conversionThreadPoolSize; }
    
    public String getSupportedOutputFormats() { return supportedOutputFormats; }
    public void setSupportedOutputFormats(String supportedOutputFormats) { this.supportedOutputFormats = supportedOutputFormats; }
}
