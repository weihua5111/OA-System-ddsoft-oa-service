package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 支付订单：记录幂等键、状态流转与人工审批留痕。 */
@Data
@TableName("sys_d9_payment_order")
public class SysD9PaymentOrder implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String orderNo;
    private Long amountCents;
    private String currency;
    private String channel;
    private String status;
    private Boolean hitlRequired;
    private String approvalStatus;
    private Long approvedBy;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
