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
 * fe_partner_price_protection 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：protect_from/protect_to 为 date 列；apply_time 为 varchar(10)；opinion 附加列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_price_protection")
public class FePartnerPriceProtectionPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long partnerId;
    private String period;
    private String sku;
    private String product;
    private BigDecimal origPrice;
    private BigDecimal newPrice;
    private Integer stockQty;
    private BigDecimal diffAmount;
    private LocalDate protectFrom;
    private LocalDate protectTo;
    private String stockScope;
    private String reason;
    private String status;
    private String settleType;
    private String applicant;
    private String applyTime;
    private String opinion;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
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
