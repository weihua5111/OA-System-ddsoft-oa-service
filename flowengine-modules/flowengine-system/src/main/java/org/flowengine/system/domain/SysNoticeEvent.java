package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 公告/通知统一事件。 */
@Data
@TableName("sys_notice_event")
public class SysNoticeEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "event_id", type = IdType.AUTO)
    private Long eventId;
    private String tenantId;
    private Long aggregateId;
    private String eventType;
    private Long actorId;
    private String payload;
    private LocalDateTime occurredAt;
}