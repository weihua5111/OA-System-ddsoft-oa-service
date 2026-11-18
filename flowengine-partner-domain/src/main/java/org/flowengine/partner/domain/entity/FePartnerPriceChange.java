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
 * 价格变更申请（契约 03 卷 §3.4 / 附录 A.100.6，真源 demo/pricebook.ts PriceChange）。
 * 20261116-chenweihua：oldValue 为申请时字段值快照（promoPrice 为 null 时记 0）；
 * oldPromoStart/oldPromoEnd 为旧促销期快照 ——「只改期不改价」的变更要能展示期变化，
 * 且审批回写后旧值仍可追溯。审批通过才回写价盘。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceChange implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long priceId;

    /** partner_price_change_field：standardPrice / channelPrice / authPrice / promoPrice */
    private String field;

    /** 变更前值快照 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal oldValue;

    /** 变更后值 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal newValue;

    /** 促销价变更必须同时给出促销起止 yyyy-MM-dd（可空） */
    private String promoStart;

    private String promoEnd;

    /** 旧促销期快照 yyyy-MM-dd（可空） */
    private String oldPromoStart;

    private String oldPromoEnd;

    /** 变更原因（必填） */
    private String reason;

    /** 申请人（登录人展示名） */
    private String applicant;

    /** 申请日期 yyyy-MM-dd */
    private String appliedAt;

    /** partner_price_change_status：pending / approved / rejected / implemented */
    private String status;

    /** 审批人 */
    private String approver;

    /** 审批日期 yyyy-MM-dd */
    private String approvedAt;

    /** 审批意见（必填，留痕） */
    private String opinion;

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