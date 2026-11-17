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
 * fe_partner_price_change 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_price_change")
public class FePartnerPriceChangePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long priceId;
    private String field;
    private BigDecimal oldValue;
    private BigDecimal newValue;
    private LocalDate promoStart;
    private LocalDate promoEnd;
    private LocalDate oldPromoStart;
    private LocalDate oldPromoEnd;
    private String reason;
    private String applicant;
    private LocalDate appliedAt;
    private String status;
    private String approver;
    private LocalDate approvedAt;
    private String opinion;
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