package org.flowengine.oaproject.task.application.job;

import org.flowengine.oaproject.task.application.service.OaTaskReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 任务提醒调度定时任务（P1-01 三档递进提醒 + P1-06 未读回执提醒）
 *
 * <p>每 10 分钟扫描一次；每档每任务每天至多一条（服务层按日期 mergeKey 去重），
 * 免打扰窗口由通知服务抑制。异常不中断应用，仅记录告警日志。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskReminderJob {

    private static final Logger log = LoggerFactory.getLogger(OaTaskReminderJob.class);

    private final OaTaskReminderService reminderService;

    public OaTaskReminderJob(OaTaskReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(cron = "0 */10 * * * ?")
    public void remind() {
        try {
            int reminders = reminderService.scanReminders();
            int unread = reminderService.scanUnreadReceipts();
            if (reminders > 0 || unread > 0) {
                log.info("[P1-01] Scheduled reminder done, reminders={}, unread={}", reminders, unread);
            }
        } catch (Exception e) {
            log.error("[P1-01] Scheduled reminder failed", e);
        }
    }
}