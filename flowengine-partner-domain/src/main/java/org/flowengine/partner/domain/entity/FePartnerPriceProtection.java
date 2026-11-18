package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格保护申请（契约 04 卷通用资源 priceProtection / 附录 A.52，真源 demo/incentive.ts PriceProtection）。
 * 20261116-chenweihua：owner 档独立归属；opinion 为审批意见附加列（契约外扩展，文档注明）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceProtection implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 期间 yyyy-MM */
    private String period;

    private String sku;

    private String product;

    /** 原提货价（元/件，6 位小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal origPrice;

    /** 新提货价（元/件，6 位小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal newPrice;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer stockQty;

    /** 价差补偿金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal diffAmount;

    /** 保护期开始 yyyy-MM-dd */
    private String protectFrom;

    /** 保护期结束 yyyy-MM-dd */
    private String protectTo;

    /** partner_stock_scope：batch / sku / channel */
    private String stockScope;

    private String reason;

    /** partner_protection_status：draft / submitted / approved / settled / rejected */
    private String status;

    /** partner_payout_type：deduct / cash */
    private String settleType;

    /** 申请人（登录 displayName） */
    private String applicant;

    /** 申请时间 yyyy-MM-dd */
    private String applyTime;

    /** 审批/兑付意见（附加列） */
    private String opinion;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
