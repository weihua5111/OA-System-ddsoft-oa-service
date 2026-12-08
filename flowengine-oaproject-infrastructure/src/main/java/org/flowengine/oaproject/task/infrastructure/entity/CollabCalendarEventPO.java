package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabCalendarEvent;

/**
 * 宿主 OA 日历事件（fe_oa_calendar_event，P2-15 任务→日程单向同步集成点）。
 *
 * <p>跨域表访问收敛在本 PO/Mapper 单一边界；仅写 source_type='collab_task' 的事件，
 * 不触碰其它来源的日程。
 *
 */
@Data
@TableName("fe_oa_calendar_event")
public class CollabCalendarEventPO implements CollabCalendarEvent, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String title;

    private String content;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String eventType;

    private Integer remindMinutes;

    private Boolean allDay;

    private Long sourceId;

    private String sourceType;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantId;
}