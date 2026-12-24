package org.flowengine.workai.application.service;

import java.util.List;
import java.util.Map;

import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 评测定时回归：默认关闭，开启后按 cron 对所有含启用用例的智能体跑全量用例，
 * runAll 会自动与上一批次比较并落入批次历史，供评测页/定时结果查看回归差异。
 */
@Component
public class AiEvalRegressionJob {

    private static final Logger log = LoggerFactory.getLogger(AiEvalRegressionJob.class);

    private final AiContentRepository contentRepo;
    private final AiEvalAppService evalService;

    @Value("${workai.eval.regression-enabled:false}")
    private boolean enabled = false;

    public AiEvalRegressionJob(AiContentRepository contentRepo, AiEvalAppService evalService) {
        this.contentRepo = contentRepo;
        this.evalService = evalService;
    }

    @Scheduled(cron = "${workai.eval.regression-cron:0 0 4 * * ?}")
    public void runScheduled() {
        if (!enabled) {
            return;
        }
        List<Map<String, Object>> targets;
        try {
            targets = contentRepo.listEvalTargets();
        } catch (Exception e) {
            log.warn("[AI] 定时评测目标查询失败：{}", e.getMessage());
            return;
        }
        for (Map<String, Object> target : targets) {
            Object tenant = target.get("tenant_id");
            Object agent = target.get("agent_id");
            if (tenant == null || agent == null) {
                continue;
            }
            Long agentId;
            try {
                agentId = agent instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(agent));
            } catch (Exception e) {
                continue;
            }
            try {
                Map<String, Object> result = evalService.runAll(
                        AiContext.system(String.valueOf(tenant), null, null), agentId, null);
                log.info("[AI] 定时评测完成 tenant={} agent={} batch={} passed={}/{}", tenant, agentId,
                        result.get("batchId"), result.get("passed"), result.get("total"));
            } catch (Exception e) {
                log.warn("[AI] 定时评测跳过 tenant={} agent={}: {}", tenant, agentId, e.getMessage());
            }
        }
    }
}
