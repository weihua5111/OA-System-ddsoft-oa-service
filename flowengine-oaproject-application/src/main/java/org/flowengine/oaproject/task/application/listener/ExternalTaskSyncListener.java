package org.flowengine.oaproject.task.application.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncEvent;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * 外部任务同步监听器（20261130-chenweihua）。
 *
 * <p>接收 CRM / 项目任务发布的 {@link TaskSyncEvent}，把任务以副本形式写入 collab_task 总表，
 * 使 /collab-task/workbench 成为所有任务的统一管理入口。同步是幂等的：
 * 以 (source, source_id) 定位，存在则更新，不存在则插入。
 *
 * <p>【事务边界】用 REQUIRES_NEW 独立事务：原系统任务保存成功后，即使同步副本失败，
 * 也不应回滚原业务；同步失败只记日志，工作台最多少显示一条，不影响 CRM/项目正常使用。
 *
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalTaskSyncListener {

    private final CollabTaskMapper taskMapper;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void onTaskSync(TaskSyncEvent event) {
        if (event == null || event.getSourceId() == null) {
            return;
        }
        try {
            if ("DELETE".equalsIgnoreCase(event.getAction())) {
                deleteBySource(event);
            } else {
                upsert(event);
            }
        } catch (Exception e) {
            // 同步失败不能影响原系统业务，记日志即可
            log.error("[TaskSync] 同步任务失败: source={}, sourceId={}, action={}",
                    event.getSource(), event.getSourceId(), event.getAction(), e);
        }
    }

    private void upsert(TaskSyncEvent event) {
        CollabTaskPO exist = taskMapper.selectOne(new LambdaQueryWrapper<CollabTaskPO>()
                .eq(CollabTaskPO::getSource, event.getSource())
                .eq(CollabTaskPO::getSourceId, event.getSourceId())
                .last("limit 1"));
        CollabTaskPO po = exist == null ? new CollabTaskPO() : exist;

        po.setTitle(event.getTitle());
        po.setDescription(event.getDescription());
        po.setType(event.getTaskType());
        po.setCategory(event.getSource());
        po.setStatus(mapStatus(event));
        po.setPriority(mapPriority(event.getPriority()));
        po.setOwnerId(event.getOwnerId());
        po.setCreatorId(event.getCreatorId());
        po.setParticipantIds(event.getParticipantIds());
        po.setDeptId(event.getDeptId());
        po.setPlanStart(event.getStartTime());
        po.setPlanEnd(event.getDeadline());
        po.setDueDate(event.getDeadline());
        po.setCompleteTime(event.getFinishTime());
        po.setProjectId("PM".equalsIgnoreCase(event.getSource()) ? event.getBizId() : null);

        // 来源与业务关联（工作台据此筛选/回跳）
        po.setSource(event.getSource());
        po.setSourceId(event.getSourceId());
        po.setBizType(event.getBizType());
        po.setBizId(event.getBizId());
        po.setBizName(event.getBizName());
        po.setSourceStatus(event.getSourceStatus());
        // 关联业务或任务改过之后回跳地址也要跟着更新，不能只在新插入时写一次
        po.setSourceUrl(event.getSourceUrl() != null ? event.getSourceUrl() : buildSourceUrl(event));

        if (exist == null) {
            po.setTaskNo("SYNC-" + event.getSource() + "-" + event.getSourceId());
            po.setLevel(1);
            po.setProgress(0);
            taskMapper.insert(po);
            log.info("[TaskSync] 新增同步任务: source={}, sourceId={}, collabTaskId={}",
                    event.getSource(), event.getSourceId(), po.getId());
        } else {
            taskMapper.updateById(po);
            log.debug("[TaskSync] 更新同步任务: source={}, sourceId={}, collabTaskId={}",
                    event.getSource(), event.getSourceId(), po.getId());
        }
    }

    private void deleteBySource(TaskSyncEvent event) {
        int rows = taskMapper.delete(new LambdaQueryWrapper<CollabTaskPO>()
                .eq(CollabTaskPO::getSource, event.getSource())
                .eq(CollabTaskPO::getSourceId, event.getSourceId()));
        log.info("[TaskSync] 删除同步任务: source={}, sourceId={}, rows={}",
                event.getSource(), event.getSourceId(), rows);
    }

    /**
     * 来源状态 → collab_task 九态。
     * CRM: not_started/doing/finished/unfinished/cancelled/timeout
     * PM : todo/doing/done/closed（状态 key 由项目配置驱动，这里按常见值兜底）
     */
    private Integer mapStatus(TaskSyncEvent event) {
        String status = event.getSourceStatus();
        if (status == null || status.isBlank()) {
            return OaTaskStatus.PENDING;
        }
        return switch (status.toLowerCase(Locale.ROOT)) {
            case "finished", "done", "completed" -> OaTaskStatus.COMPLETED;
            case "doing", "in_progress", "in-progress" -> OaTaskStatus.IN_PROGRESS;
            case "cancelled", "canceled", "closed" -> OaTaskStatus.CANCELLED;
            case "unfinished", "timeout" -> OaTaskStatus.PAUSED;
            case "draft" -> OaTaskStatus.DRAFT;
            default -> OaTaskStatus.PENDING;
        };
    }

    /** 来源优先级 → collab_task 1低/2中/3高/4紧急 */
    private Integer mapPriority(String priority) {
        if (priority == null || priority.isBlank()) {
            return 2;
        }
        return switch (priority.toLowerCase(Locale.ROOT)) {
            case "紧急", "urgent", "p0" -> 4;
            case "高", "high", "重要", "important", "p1" -> 3;
            case "低", "low", "p3" -> 1;
            default -> 2;
        };
    }

    private String buildSourceUrl(TaskSyncEvent event) {
        if ("CRM".equalsIgnoreCase(event.getSource())) {
            return "/crms/office/task/detail?id=" + event.getSourceId();
        }
        if ("PM".equalsIgnoreCase(event.getSource())) {
            return "/pm/projects/detail/" + event.getBizId() + "?tab=tasks&taskId=" + event.getSourceId();
        }
        return null;
    }
}
