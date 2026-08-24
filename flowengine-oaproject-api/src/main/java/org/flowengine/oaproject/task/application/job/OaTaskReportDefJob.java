package org.flowengine.oaproject.task.application.job;

import org.flowengine.oaproject.task.application.service.OaTaskReportDefService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 自定义报表订阅调度任务（B-P4-01）
 *
 * <p>每天 03:00 对所有启用的订阅报表执行一次生成；异常不中断应用，仅记录告警日志。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskReportDefJob {

    private static final Logger log = LoggerFactory.getLogger(OaTaskReportDefJob.class);

    private final OaTaskReportDefService reportDefService;

    public OaTaskReportDefJob(OaTaskReportDefService reportDefService) {
        this.reportDefService = reportDefService;
    }

    @Scheduled(cron = "0 0 3 * * ?")
    public void generateSubscribed() {
        try {
            int count = reportDefService.generateSubscribed();
            log.info("[B-P4-01] Scheduled subscribed report generation done, count={}", count);
        } catch (Exception e) {
            log.error("[B-P4-01] Scheduled subscribed report generation failed", e);
        }
    }
}