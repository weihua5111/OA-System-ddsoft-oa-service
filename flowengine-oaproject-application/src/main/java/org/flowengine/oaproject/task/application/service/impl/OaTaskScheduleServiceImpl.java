package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.service.OaTaskScheduleService;
import org.flowengine.oaproject.task.domain.model.CollabTaskLog;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.repository.CollabTaskLogStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 甘特批量排程服务实现（B-P2-06）
 *
 * <p>将一批任务的计划开始/结束/截止日期整体平移指定天数，并追加审计日志。
 *
 */
@Service
public class OaTaskScheduleServiceImpl implements OaTaskScheduleService {

    private final CollabTaskStorePort taskPort;
    private final CollabTaskLogStorePort logPort;

    public OaTaskScheduleServiceImpl(CollabTaskStorePort taskPort,
                                     CollabTaskLogStorePort logPort) {
        this.taskPort = taskPort;
        this.logPort = logPort;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchSchedule(List<Long> taskIds, int shiftDays, Long operatorId, String operatorName) {
        if (taskIds == null || taskIds.isEmpty() || shiftDays == 0) {
            return 0;
        }
        List<CollabTask> tasks = taskPort.selectList(Wrappers.<CollabTask>query()
                .in("id", taskIds));
        int updated = 0;
        LocalDateTime now = LocalDateTime.now();
        for (CollabTask po : tasks) {
            LocalDateTime oldStart = po.getPlanStart();
            LocalDateTime oldEnd = po.getPlanEnd();
            LocalDateTime oldDue = po.getDueDate();
            po.setPlanStart(shift(oldStart, shiftDays));
            po.setPlanEnd(shift(oldEnd, shiftDays));
            po.setDueDate(shift(oldDue, shiftDays));
            po.setUpdateTime(now);
            po.setUpdateBy(operatorId);
            taskPort.updateById(po);
            appendLog(po.getId(), oldStart, oldEnd, oldDue, po, operatorId, operatorName);
            updated++;
        }
        return updated;
    }

    private static LocalDateTime shift(LocalDateTime t, int days) {
        return t == null ? null : t.plusDays(days);
    }

    private void appendLog(Long taskId, LocalDateTime oldStart, LocalDateTime oldEnd, LocalDateTime oldDue,
                           CollabTask po, Long operatorId, String operatorName) {
        CollabTaskLog log = logPort.create();
        log.setTaskId(taskId);
        log.setActionType("schedule");
        log.setActionDesc("批量排程平移 " + (oldStart == null ? "?" : oldStart) + " → "
                + (po.getPlanStart() == null ? "?" : po.getPlanStart()));
        log.setBeforeValue(oldStart + "|" + oldEnd + "|" + oldDue);
        log.setAfterValue(po.getPlanStart() + "|" + po.getPlanEnd() + "|" + po.getDueDate());
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreateTime(LocalDateTime.now());
        logPort.insert(log);
    }
}