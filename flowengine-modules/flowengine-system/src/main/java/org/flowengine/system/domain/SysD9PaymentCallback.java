package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 支付回调留痕：仅保存签名摘要用于追溯，密钥不入库。 */
@Data
@TableName("sys_d9_payment_callback")
public class SysD9PaymentCallback implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String callbackId;
    private String orderNo;
    private String eventType;
    private String payload;
    private String signature;
    private String status;
    private LocalDateTime processedAt;
    private LocalDateTime createdAt;
}
