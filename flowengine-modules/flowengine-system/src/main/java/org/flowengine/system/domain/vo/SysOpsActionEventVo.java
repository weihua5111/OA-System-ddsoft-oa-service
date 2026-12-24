package org.flowengine.system.domain.vo;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 运维事件视图。 */
@Data
public class SysOpsActionEventVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long eventId;
    private String action;
    private String target;
    private Long actorId;
    private String result;
    private String detail;
    private LocalDateTime occurredAt;
}