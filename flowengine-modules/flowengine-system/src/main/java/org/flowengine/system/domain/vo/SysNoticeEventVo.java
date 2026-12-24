package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 公告事件视图。 */
@Data
public class SysNoticeEventVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long eventId;
    private Long aggregateId;
    private String eventType;
    private Long actorId;
    private String payload;
    private LocalDateTime occurredAt;
}