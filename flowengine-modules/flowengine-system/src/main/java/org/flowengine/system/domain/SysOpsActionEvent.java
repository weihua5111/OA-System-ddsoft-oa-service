package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 运维 Action 审计事件。 */
@Data
@TableName("sys_ops_action_event")
public class SysOpsActionEvent implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "event_id", type = IdType.AUTO)
    private Long eventId;
    private String tenantId;
    private String action;
    private String target;
    private Long actorId;
    private String result;
    private String detail;
    private LocalDateTime occurredAt;
}