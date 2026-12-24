package org.flowengine.workai.application.service;

import java.time.LocalDateTime;

import org.flowengine.workai.domain.port.AiChatRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 运行记录过期清理：按保留天数删除历史 fe_ai_run / fe_ai_run_step，避免表膨胀。 */
@Component
public class AiRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(AiRetentionJob.class);

    private final AiChatRepository chatRepo;

    @Value("${workai.ai-run-retention-days:90}")
    private int retentionDays = 90;

    public AiRetentionJob(AiChatRepository chatRepo) {
        this.chatRepo = chatRepo;
    }

    @Scheduled(cron = "${workai.retention-cron:0 30 3 * * ?}")
    public int purgeExpired() {
        int days = Math.max(1, retentionDays);
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        int deleted = chatRepo.purgeRunsBefore(cutoff);
        if (deleted > 0) {
            log.info("[AI] 已清理 {} 条早于 {} 的运行记录", deleted, cutoff);
        }
        return deleted;
    }
}