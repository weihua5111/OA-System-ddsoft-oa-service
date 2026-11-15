package org.flowengine.oaproject.task.application.job;

import org.flowengine.oaproject.task.application.service.OaTaskMetricService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 任务度量每日快照定时任务（P2-10）
 *
 * <p>每天 00:10 落当日快照，供燃尽/累积流历史曲线。异常不中断应用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskMetricSnapshotJob {

    private static final Logger log = LoggerFactory.getLogger(OaTaskMetricSnapshotJob.class);

    private final OaTaskMetricService metricService;

    public OaTaskMetricSnapshotJob(OaTaskMetricService metricService) {
        this.metricService = metricService;
    }

    @Scheduled(cron = "0 10 0 * * ?")
    public void snapshot() {
        try {
            int count = metricService.snapshotDaily();
            log.info("[P2-10] Metric snapshot done, rows={}", count);
        } catch (Exception e) {
            log.error("[P2-10] Metric snapshot failed", e);
        }
    }
}