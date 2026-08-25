package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 20260405-OnlyOffice 配置类
 * 用于配置 OnlyOffice Document Server 连接信息
 */
@Data
@Component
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
