package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.service.OaTaskScheduleService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskLogMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 甘特批量排程服务实现（B-P2-06）
 *
 * <p>将一批任务的计划开始/结束/截止日期整体平移指定天数，并追加审计日志。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskScheduleServiceImpl implements OaTaskScheduleService {

    private final CollabTaskMapper taskMapper;
    private final CollabTaskLogMapper logMapper;

    public OaTaskScheduleServiceImpl(CollabTaskMapper taskMapper,
                                     CollabTaskLogMapper logMapper) {
        this.taskMapper = taskMapper;
        this.logMapper = logMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchSchedule(List<Long> taskIds, int shiftDays, Long operatorId, String operatorName) {
        if (taskIds == null || taskIds.isEmpty() || shiftDays == 0) {
            return 0;
        }
        List<CollabTaskPO> tasks = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                .in(CollabTaskPO::getId, taskIds));
        int updated = 0;
        LocalDateTime now = LocalDateTime.now();
        for (CollabTaskPO po : tasks) {
            LocalDateTime oldStart = po.getPlanStart();
            LocalDateTime oldEnd = po.getPlanEnd();
            LocalDateTime oldDue = po.getDueDate();
            po.setPlanStart(shift(oldStart, shiftDays));
            po.setPlanEnd(shift(oldEnd, shiftDays));
            po.setDueDate(shift(oldDue, shiftDays));
            po.setUpdateTime(now);
            po.setUpdateBy(operatorId);
            taskMapper.updateById(po);
            appendLog(po.getId(), oldStart, oldEnd, oldDue, po, operatorId, operatorName);
            updated++;
        }
        return updated;
    }

    private static LocalDateTime shift(LocalDateTime t, int days) {
        return t == null ? null : t.plusDays(days);
    }

    private void appendLog(Long taskId, LocalDateTime oldStart, LocalDateTime oldEnd, LocalDateTime oldDue,
                           CollabTaskPO po, Long operatorId, String operatorName) {
        CollabTaskLogPO log = new CollabTaskLogPO();
        log.setTaskId(taskId);
        log.setActionType("schedule");
        log.setActionDesc("批量排程平移 " + (oldStart == null ? "?" : oldStart) + " → "
                + (po.getPlanStart() == null ? "?" : po.getPlanStart()));
        log.setBeforeValue(oldStart + "|" + oldEnd + "|" + oldDue);
        log.setAfterValue(po.getPlanStart() + "|" + po.getPlanEnd() + "|" + po.getDueDate());
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }
}