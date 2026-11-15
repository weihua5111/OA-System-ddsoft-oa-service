package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.infrastructure.entity.CollabCalendarEventPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabCalendarEventMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 任务→宿主日程单向同步（P2-15）。
 *
 * <p>任务截止日写入负责人日程（source_type='collab_task' 幂等 upsert）；
 * 同步是旁路副作用，失败仅记日志不影响任务主流程。会议集成按用户指示维持暂缓。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class OaTaskCalendarSync {

    private static final Logger log = LoggerFactory.getLogger(OaTaskCalendarSync.class);
    private static final String SOURCE_TYPE = "collab_task";

    private final CollabCalendarEventMapper eventMapper;

    public OaTaskCalendarSync(CollabCalendarEventMapper eventMapper) {
        this.eventMapper = eventMapper;
    }

    public void sync(CollabTaskPO task) {
        try {
            if (task.getOwnerId() == null || task.getDueDate() == null) {
                return;
            }
            CollabCalendarEventPO existing = eventMapper.selectOne(Wrappers.<CollabCalendarEventPO>lambdaQuery()
                    .eq(CollabCalendarEventPO::getSourceType, SOURCE_TYPE)
                    .eq(CollabCalendarEventPO::getSourceId, task.getId()));
            LocalDateTime start = task.getPlanStart() != null ? task.getPlanStart() : task.getDueDate().toLocalDate().atStartOfDay();
            if (existing == null) {
                CollabCalendarEventPO ev = new CollabCalendarEventPO();
                ev.setUserId(task.getOwnerId());
                ev.setTitle("任务截止：" + task.getTitle());
                ev.setContent("任务编号 " + task.getTaskNo() + "，请及时处理。");
                ev.setStartTime(start);
                ev.setEndTime(task.getDueDate());
                ev.setEventType("task");
                ev.setAllDay(Boolean.TRUE);
                ev.setRemindMinutes(60);
                ev.setSourceId(task.getId());
                ev.setSourceType(SOURCE_TYPE);
                ev.setCreateBy(String.valueOf(task.getUpdateBy()));
                ev.setCreateTime(LocalDateTime.now());
                ev.setDelFlag("0");
                eventMapper.insert(ev);
            } else {
                existing.setTitle("任务截止：" + task.getTitle());
                existing.setStartTime(start);
                existing.setEndTime(task.getDueDate());
                existing.setUserId(task.getOwnerId());
                existing.setUpdateBy(String.valueOf(task.getUpdateBy()));
                existing.setUpdateTime(LocalDateTime.now());
                eventMapper.updateById(existing);
            }
        } catch (Exception e) {
            log.error("[P2-15] 任务日程同步失败 taskId={}", task.getId(), e);
        }
    }
}