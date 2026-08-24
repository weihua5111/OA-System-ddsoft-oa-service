package org.flowengine.oaproject.task.application.job;

import org.flowengine.oaproject.task.application.service.OaTaskRiskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 任务风险扫描定时任务（B-P2-01）
 *
 * <p>每晚自动扫描未终结任务，识别逾期/滞后/久未更新/阻塞风险并落库，
 * 供 {@code /oa/task/risk} 列表查询与一键督办。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskRiskScanTask {

    private static final Logger log = LoggerFactory.getLogger(OaTaskRiskScanTask.class);

    private final OaTaskRiskService riskService;

    public OaTaskRiskScanTask(OaTaskRiskService riskService) {
        this.riskService = riskService;
    }

    /** 每天 02:30 全量扫描一次；异常不中断应用，仅记录告警日志。 */
    @Scheduled(cron = "0 30 2 * * ?")
    public void scan() {
        try {
            int created = riskService.scanRisks();
            log.info("[B-P2-01] Scheduled risk scan done, created={}", created);
        } catch (Exception e) {
            log.error("[B-P2-01] Scheduled risk scan failed", e);
        }
    }
}