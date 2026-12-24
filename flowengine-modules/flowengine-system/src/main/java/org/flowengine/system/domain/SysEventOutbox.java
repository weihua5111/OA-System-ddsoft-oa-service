package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 事务内 Outbox 事件。 */
@Data
@TableName("sys_event_outbox")
public class SysEventOutbox implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "outbox_id", type = IdType.AUTO)
    private Long outboxId;
    private String tenantId;
    private String eventId;
    private String eventType;
    private String eventVersion;
    private String aggregateType;
    private String aggregateId;
    private String payload;
    private String correlationId;
    private String status;
    private Integer retryCount;
    private String lastError;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
}