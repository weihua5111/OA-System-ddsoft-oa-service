package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 消费者幂等记录。 */
@Data
@TableName("sys_event_consume_log")
public class SysEventConsumeLog implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "consume_id", type = IdType.AUTO)
    private Long consumeId;
    private String tenantId;
    private String consumer;
    private String eventId;
    private LocalDateTime consumedAt;
}