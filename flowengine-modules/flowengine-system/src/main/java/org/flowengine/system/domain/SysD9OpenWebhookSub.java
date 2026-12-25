package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Webhook 订阅配置，仅保存目标地址与签名密钥哈希。 */
@Data
@TableName("sys_d9_open_webhook_sub")
public class SysD9OpenWebhookSub implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String webhookId;
    private String eventTypes;
    private String targetUrl;
    private String secretHash;
    private String status;
    private LocalDateTime createdAt;
}
