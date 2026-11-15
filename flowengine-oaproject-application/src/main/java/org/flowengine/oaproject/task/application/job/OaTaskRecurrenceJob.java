package org.flowengine.oaproject.task.application.job;

import org.flowengine.oaproject.task.application.service.OaTaskRecurrenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 重复任务生成定时任务（P1-04）
 *
 * <p>每天 00:30 扫描启用的重复规则，命中当日周期且间隔已到的生成新实例；
 * 水位 lastGenDate 保证同规则同日不重复生成。异常不中断应用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskRecurrenceJob {

    private static final Logger log = LoggerFactory.getLogger(OaTaskRecurrenceJob.class);

    private final OaTaskRecurrenceService recurrenceService;

    public OaTaskRecurrenceJob(OaTaskRecurrenceService recurrenceService) {
        this.recurrenceService = recurrenceService;
    }

    @Scheduled(cron = "0 30 0 * * ?")
    public void generate() {
        try {
            int generated = recurrenceService.generateDueInstances();
            log.info("[P1-04] Scheduled recurrence generation done, generated={}", generated);
        } catch (Exception e) {
            log.error("[P1-04] Scheduled recurrence generation failed", e);
        }
    }
}