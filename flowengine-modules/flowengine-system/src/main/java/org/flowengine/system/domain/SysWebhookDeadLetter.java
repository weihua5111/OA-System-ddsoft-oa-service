package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Webhook 重试耗尽死信。 */
@Data
@TableName("sys_webhook_dead_letter")
public class SysWebhookDeadLetter implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "dead_id", type = IdType.AUTO)
    private Long deadId;
    private String tenantId;
    private String webhookId;
    private String eventType;
    private String payload;
    private String signature;
    private Integer retryCount;
    private String lastError;
    private LocalDateTime createdAt;
}