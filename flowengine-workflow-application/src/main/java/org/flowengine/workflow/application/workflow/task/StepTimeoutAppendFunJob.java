package org.flowengine.workflow.application.workflow.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.SubmitPostProcessService;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepTimeoutFiredMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepTimeoutFiredPO;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 步骤超时附加操作扫描器。
 *
 * <p>每 60 秒扫描一次：步骤限办时间（limitTime，小时）已到、仍在本步骤待办、
 * 且配置了 stepTimeOut 附加操作时，触发一次附加操作。
 *
 * <p>并发与重启安全：先写 {@code fe_wf_step_timeout_fired} 占位（ON CONFLICT DO NOTHING），
 * 抢到才执行；因此多实例部署和重启都不会重复触发。占位后不再重试，
 * 避免外部 SQL/接口在超时后被反复执行。
 *
 * <p>扫描是只读 + 限量（SQL 层 LIMIT 200），单条异常被吞掉并计数，不会打断整轮。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepTimeoutAppendFunJob {

    private final StepTimeoutFiredMapper stepTimeoutFiredMapper;
    private final SubmitPostProcessService submitPostProcessService;

    @Scheduled(fixedDelayString = "${workflow.step-timeout.scan-ms:60000}", initialDelay = 60000)
    public void scanTimeoutSteps() {
        try {
            List<StepTimeoutFiredPO> candidates = stepTimeoutFiredMapper.selectTimeoutCandidates();
            if (candidates == null || candidates.isEmpty()) {
                return;
            }
            int fired = 0;
            int skipped = 0;
            for (StepTimeoutFiredPO candidate : candidates) {
                try {
                    if (stepTimeoutFiredMapper.insertIfAbsent(
                            candidate.getInstId(), candidate.getStepId()) == 0) {
                        skipped++;
                        continue;
                    }
                    submitPostProcessService.triggerAppendFun(
                            candidate.getInstId(), candidate.getStepId(),
                            SubmitPostProcessService.APPEND_FUN_STEP_TIMEOUT, null, "system");
                    fired++;
                } catch (Exception e) {
                    skipped++;
                    log.warn("[步骤超时] 触发失败: instId={}, stepId={}, err={}",
                            candidate.getInstId(), candidate.getStepId(), e.getMessage());
                }
            }
            if (fired > 0 || skipped > 0) {
                log.info("[步骤超时] 扫描完成: 候选={}, 已触发={}, 跳过={}",
                        candidates.size(), fired, skipped);
            }
        } catch (Exception e) {
            log.error("[步骤超时] 扫描异常", e);
        }
    }
}
