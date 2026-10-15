package org.flowengine.workflow.application.workflow.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.TimingSubmitApplicationService;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时提交任务调度器
 *
 * <p>使用 @Scheduled 每分钟扫描待执行的定时提交记录并执行。
 *
 * <p>高并发设计:
 * <ul>
 *   <li>使用 Virtual Threads 处理异步执行</li>
 *   <li>批量处理，每次最多处理100条</li>
 *   <li>失败重试机制</li>
 * </ul>
 *
 * @author 陈伟华 Developer
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimingSubmitTask {

    private static final int BATCH_SIZE = 100;

    private final TimingSubmitMapper instTimingSubmitMapper;
    private final TimingSubmitApplicationService timingSubmitApplicationService;

    /**
     * 每分钟扫描并执行到期的定时提交
     */
    @Scheduled(fixedRate = 60000)
    public void executeExpiredSubmits() {
        log.debug("定时提交调度器开始扫描待执行记录...");

        try {
            // 20261015-chenweihua：改用 selectPendingSubmits。
            // 原来这里用 selectList 只按 status=pending 过滤，没有 submit_time 条件，
            // 设定为「明天 9:00 自动提交」的记录会在保存后的下一次扫描（本任务 60 秒一轮）就被执行掉；
            // 而且 selectList 无 LIMIT，会把全部 pending 记录一次性拉进内存再在循环里截断。
            List<TimingSubmitPO> expiredList = instTimingSubmitMapper.selectPendingSubmits(
                    LocalDateTime.now(), BATCH_SIZE);

            if (expiredList == null || expiredList.isEmpty()) {
                log.debug("无到期的定时提交记录");
                return;
            }

            log.info("发现{}条到期的定时提交记录", expiredList.size());

            int executed = 0;
            int skipped = 0;
            int failed = 0;

            for (TimingSubmitPO submit : expiredList) {
                try {
                    // 20261015-chenweihua：状态流转统一交给 executeTimingSubmit，调度器不再自己改状态。
                    // 原来这里是先 updateById 把状态改成 executing，再调用 executeTimingSubmit；
                    // 而该方法开头校验「状态必须是 pending」，于是每次都在校验处直接 return，
                    // executeSubmit 从未被调用，调度器随后又把记录标成 completed ——
                    // 结果是记录显示已完成，但流程任务实际从未提交，定时提交功能静默失效。
                    //
                    // 20261015 二次整改：改为按返回值分类计数。
                    // 原先把「CAS 抢占失败」的静默返回也计入 processed，导致日志里的成功数虚高 ——
                    // 多实例部署下每轮扫描都会有一半节点在抢失败，成功数却按全部到期记录统计。
                    TimingSubmitApplicationService.ExecuteOutcome outcome =
                            timingSubmitApplicationService.executeTimingSubmit(submit.getId());

                    switch (outcome) {
                        case EXECUTED -> executed++;
                        case FAILED -> failed++;
                        // NOT_FOUND 与 SKIPPED 都不算执行：前者记录已消失，后者本轮没轮到它
                        default -> skipped++;
                    }
                } catch (Exception e) {
                    log.error("执行定时提交失败: id={}", submit.getId(), e);
                    failed++;
                    markAsFailed(submit.getId(), e.getMessage());
                }
            }

            log.info("定时提交调度器完成: 成功={}, 失败={}, 未执行={}", executed, failed, skipped);

        } catch (Exception e) {
            log.error("定时提交调度器执行异常", e);
        }
    }

    /**
     * 标记为失败
     */
    private void markAsFailed(String id, String errorMessage) {
        try {
            TimingSubmitPO submit = instTimingSubmitMapper.selectById(id);
            if (submit != null) {
                submit.setStatus("failed");
                submit.setUpdateTime(java.time.LocalDateTime.now());
                instTimingSubmitMapper.updateById(submit);
            }
            log.warn("定时提交失败: id={}, error={}", id, errorMessage);
        } catch (Exception e) {
            log.error("标记失败状态异常: id={}", id, e);
        }
    }
}
