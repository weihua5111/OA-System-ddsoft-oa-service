package org.flowengine.audit.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.audit.application.service.ControlDashboardService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 内控看板读模型日刷新任务（可选装配）。
 *
 * <p>装配开关：`audit.dashboard.refresh.enabled=true` 才注册；默认关闭，避免影响现有调度启动。
 * 平台启动类已声明 `@EnableScheduling`，开关打开后 cron 任务生效；任务内部异常被捕获并记录，
 * 不会中断其他定时任务。日刷新仅预热读模型并留痕，不写业务表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "audit.dashboard.refresh.enabled", havingValue = "true")
public class ControlDashboardRefreshScheduler {

    private final ControlDashboardService dashboardService;

    /** 每日 02:00 刷新预热内控看板读模型。 */
    @Scheduled(cron = "0 0 2 * * ?")
    public void refreshDaily() {
        try {
            dashboardService.refresh("scheduler");
            log.debug("audit control dashboard refreshed by daily scheduler");
        } catch (Exception e) {
            log.error("audit control dashboard daily refresh failed", e);
        }
    }
}
