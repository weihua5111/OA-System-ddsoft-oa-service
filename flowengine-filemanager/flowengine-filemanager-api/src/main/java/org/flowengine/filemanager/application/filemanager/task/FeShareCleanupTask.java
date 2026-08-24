package org.flowengine.filemanager.application.filemanager.task;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 20260603-分享清理定时任务
 * 定期清理无效分享：过期的分享、文件已删除的分享
 */
@Slf4j
@Component
public class FeShareCleanupTask {

    private final FeFileAuthShareService authShareService;

    public FeShareCleanupTask(FeFileAuthShareService authShareService) {
        this.authShareService = authShareService;
    }

    /**
     * 20260603-每天凌晨3点执行：清理无效分享
     * 删除过期的分享和文件已删除的分享
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanupInvalidShares() {
        try {
            log.info("[分享清理定时任务] 开始执行...");

            // 先统计无效分享数量
            Map<String, Object> invalidCount = authShareService.countInvalidShares();
            int totalInvalid = (int) invalidCount.get("totalInvalidCount");
            int expiredCount = (int) invalidCount.get("expiredCount");
            int fileNotExistsCount = (int) invalidCount.get("fileNotExistsCount");

            if (totalInvalid == 0) {
                log.info("[分享清理定时任务] 无需清理，当前无无效分享");
                return;
            }

            log.info("[分享清理定时任务] 发现无效分享: 过期={}, 文件已删除={}, 合计={}",
                    expiredCount, fileNotExistsCount, totalInvalid);

            // 执行清理
            Map<String, Object> result = authShareService.deleteInvalidShares();

            log.info("[分享清理定时任务] 执行完成: 删除过期分享={}条, 删除文件已删除分享={}条, 删除分享用户关联={}条",
                    result.get("expiredCount"), result.get("fileNotExistsCount"), result.get("shareUserCount"));

        } catch (Exception e) {
            log.error("[分享清理定时任务] 执行失败", e);
        }
    }

    /**
     * 20260603-每小时执行一次：检查并清理无效分享（快速检查）
     * 仅记录数量，不执行清理
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void checkInvalidShares() {
        try {
            Map<String, Object> invalidCount = authShareService.countInvalidShares();
            int totalInvalid = (int) invalidCount.get("totalInvalidCount");

            if (totalInvalid > 0) {
                log.info("[分享清理检查] 当前有{}个无效分享待清理 (过期={}, 文件已删除={})",
                        totalInvalid, invalidCount.get("expiredCount"), invalidCount.get("fileNotExistsCount"));
            }

        } catch (Exception e) {
            log.error("[分享清理检查] 执行失败", e);
        }
    }
}
