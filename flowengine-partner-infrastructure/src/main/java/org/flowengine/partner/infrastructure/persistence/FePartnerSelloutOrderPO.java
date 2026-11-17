package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_sellout_order 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_sellout_order")
public class FePartnerSelloutOrderPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String orderNo;
    private Long partnerId;
    private Long storeId;
    private String sku;
    private String line;
    private BigDecimal qty;
    private BigDecimal amount;
    private LocalDate orderDate;
    private String status;
    private String returnReason;
    private String remark;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}