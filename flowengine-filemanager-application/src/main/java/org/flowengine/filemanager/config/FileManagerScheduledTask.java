package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService;
import org.flowengine.filemanager.application.filemanager.service.FeFilePreviewService;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 20260330-文件管理模块-定时任务配置
 * 遵循《SpringBoot 大型企业后台高性能架构约束文档》
 * 
 * 定时任务：
 * 1. 清理过期分片上传记录（每小时）
 * 2. 清理过期预览缓存（每小时）
 */
@Slf4j
@Component
@EnableScheduling
public class FileManagerScheduledTask {

    private final FeFileManagerEnhancedService enhancedService;
    private final FeFilePreviewService previewService;

    public FileManagerScheduledTask(FeFileManagerEnhancedService enhancedService,
                                 FeFilePreviewService previewService) {
        this.enhancedService = enhancedService;
        this.previewService = previewService;
    }

    /**
     * 20260330-清理过期分片上传记录
     * 每小时执行一次
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：调用已实现的 cleanupExpiredUploads 清理过期分片
     */
    @Scheduled(fixedDelay = 3600000)
    public void cleanupExpiredUploads() {
        try {
            int count = enhancedService.cleanupExpiredUploads();
            if (count > 0) {
                log.info("清理过期分片上传: {}个批次", count);
            }
        } catch (Exception e) {
            log.error("清理过期分片上传失败", e);
        }
    }

    /**
     * 20260330-清理过期预览缓存
     * 每小时执行一次，清理7天前的预览缓存
     */
    @Scheduled(fixedDelay = 3600000)
    public void cleanupExpiredPreviewCache() {
        try {
            int count = previewService.cleanupExpiredCache();
            if (count > 0) {
                log.info("清理过期预览缓存: {}条", count);
            }
        } catch (Exception e) {
            log.error("清理过期预览缓存失败", e);
        }
    }
}
