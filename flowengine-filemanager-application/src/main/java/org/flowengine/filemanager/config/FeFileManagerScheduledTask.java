package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeAsyncTaskMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerShareMapper;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 20260328-陈伟华-文件管理定时任务
 * 用于清理过期数据
 */
@Slf4j
@Component
@EnableScheduling
public class FeFileManagerScheduledTask {

    /**
     * 20261115-chenweihua：P0-01 回收站清理改走应用服务。
     * 原实现直调 recycleMapper.deleteExpired() 只删台账行，
     * 主表记录与物理文件永不回收；现联动软删主表并在事务提交后删物理文件。
     */
    private final FeFileOperationService fileOperationService;
    private final FeFileManagerShareMapper shareMapper;
    private final FeAsyncTaskMapper asyncTaskMapper;
    // 20261123-chenweihua：统一上传入口的临时态回收
    private final org.flowengine.filemanager.application.filemanager.service.FeFileTempStateService tempStateService;

    public FeFileManagerScheduledTask(FeFileOperationService fileOperationService,
                                     FeFileManagerShareMapper shareMapper,
                                     FeAsyncTaskMapper asyncTaskMapper,
                                     org.flowengine.filemanager.application.filemanager.service.FeFileTempStateService tempStateService) {
        this.fileOperationService = fileOperationService;
        this.shareMapper = shareMapper;
        this.asyncTaskMapper = asyncTaskMapper;
        this.tempStateService = tempStateService;
    }

    /**
     * 20261123-chenweihua：每天凌晨 3 点回收"上传了但业务没登记"的临时态文件（超过 72 小时）。
     *
     * <p>与 2 点的回收站清理错开一小时，避免两个任务同时扫 {@code fe_file_manager}。</p>
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void purgeTempUploads() {
        try {
            int count = tempStateService.purgeExpired();
            if (count > 0) {
                log.info("[TempCleanup] 本轮回收临时态文件 {} 条", count);
            }
        } catch (Exception e) {
            log.error("[TempCleanup] 临时态回收任务异常", e);
        }
    }

    /**
     * 20260328-陈伟华-每天凌晨2点执行：清理过期回收站记录
     * 回收站文件30天后自动清理
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredRecycle() {
        try {
            int count = fileOperationService.purgeExpiredRecycle();
            if (count > 0) {
                log.info("[文件管理] 清理过期回收站记录 {} 条", count);
            }
        } catch (Exception e) {
            log.error("[文件管理] 清理过期回收站记录失败", e);
        }
    }

    /**
     * 20260328-陈伟华-每天凌晨3点执行：清理过期分享
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanupExpiredShare() {
        try {
            int count = shareMapper.deleteExpired();
            if (count > 0) {
                log.info("[文件管理] 清理过期分享 {} 条", count);
            }
        } catch (Exception e) {
            log.error("[文件管理] 清理过期分享失败", e);
        }
    }

    /**
     * 20260328-陈伟华-每天凌晨4点执行：清理过期异步任务（30天前已完成的任务）
     */
    @Scheduled(cron = "0 0 4 * * ?")
    public void cleanupExpiredTasks() {
        try {
            int count = asyncTaskMapper.deleteExpired();
            if (count > 0) {
                log.info("[文件管理] 清理过期任务 {} 条", count);
            }
        } catch (Exception e) {
            log.error("[文件管理] 清理过期任务失败", e);
        }
    }
}
