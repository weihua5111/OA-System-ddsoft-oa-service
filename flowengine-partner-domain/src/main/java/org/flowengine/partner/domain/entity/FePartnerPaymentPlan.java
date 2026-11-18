package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 付款申请（结算域，契约 02 §2.4 / 附录 A.100.2，真源 demo/settlement.ts PaymentRequest）。
 *
 * <p>完整专项形：trail 为审批轨迹 JSON 数组 [{stage,operator,at,opinion}]。
 * 通用桥接 /partner/payment 由本表投影简化形（payNo/supplier/amount/dueDate/status/terms）。
 * owner/dept 随所属发票继承；状态机 approving→approved→paid。
 * 表名 fe_partner_payment_plan 沿用契约 §2.1 建议表名，实体语义为付款申请 PaymentRequest。
 */
@Data
@Accessors(chain = true)
public class FePartnerPaymentPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long invoiceId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 付款金额（万元，已扣抵扣项的净额） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;
    /** cash/note */
    private String method;
    /** approving/approved/paid */
    private String status;
    private String appliedBy;
    /** 申请日期 yyyy-MM-dd */
    private String appliedAt;
    /** 审批轨迹 JSON 数组 [{stage,operator,at,opinion}] */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String trail;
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