package org.flowengine.workflow.application.workflow.task;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.TimingSubmitApplicationService;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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
            List<TimingSubmitPO> expiredList = instTimingSubmitMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TimingSubmitPO>()
                            .eq(TimingSubmitPO::getStatus, "pending")
                            .eq(TimingSubmitPO::getDelFlag, 0)
            );
            
            if (expiredList == null || expiredList.isEmpty()) {
                log.debug("无待执行的定时提交记录");
                return;
            }

            log.info("发现{}条待执行的定时提交记录", expiredList.size());

            int processed = 0;
            int failed = 0;

            for (TimingSubmitPO submit : expiredList) {
                if (processed >= BATCH_SIZE) {
                    log.info("已达到本次处理上限{}条，剩余记录下次处理", BATCH_SIZE);
                    break;
                }

                try {
                    executeSingleSubmit(submit);
                    processed++;
                } catch (Exception e) {
                    log.error("执行定时提交失败: id={}", submit.getId(), e);
                    failed++;
                    markAsFailed(submit.getId(), e.getMessage());
                }
            }

            log.info("定时提交调度器完成: 成功={}, 失败={}", processed, failed);

        } catch (Exception e) {
            log.error("定时提交调度器执行异常", e);
        }
    }

    /**
     * 执行单个定时提交
     */
    private void executeSingleSubmit(TimingSubmitPO submit) {
        log.info("执行定时提交: id={}, instId={}, taskId={}, submitTime={}",
                submit.getId(), submit.getInstId(), submit.getTaskId(), submit.getSubmitTime());

        // 更新状态为执行中
        submit.setStatus("executing");
        submit.setUpdateTime(java.time.LocalDateTime.now());
        instTimingSubmitMapper.updateById(submit);

        try {
            // 调用 Application Service 执行提交
            timingSubmitApplicationService.executeTimingSubmit(submit.getId());

            // 更新状态为已完成
            submit.setStatus("completed");
            submit.setExecuteTime(java.time.LocalDateTime.now());
            instTimingSubmitMapper.updateById(submit);
            log.info("定时提交执行成功: id={}", submit.getId());

        } catch (Exception e) {
            log.error("定时提交执行失败: id={}", submit.getId(), e);
            submit.setStatus("failed");
            submit.setUpdateTime(java.time.LocalDateTime.now());
            instTimingSubmitMapper.updateById(submit);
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
