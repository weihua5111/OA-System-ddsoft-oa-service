package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投标保证金（契约 06 卷 §6.5，表 fe_tender_deposit，附录 A.100.25 Deposit）。
 * 20261117-chenweihua：amount 上限=项目估算价×2%（容差 0.0001）；capRatio 占估算价比例（0–1）。
 * interest=金额×0.0005（四位）；status unpaid/paid/verified/refunded/forfeited。各 At 带小时。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderDeposit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long registrationId;

    /** 缴纳方式 cash/transfer/guarantee/insurance */
    private String method;

    /** 保证金金额（万元） */
    private BigDecimal amount;

    /** 占估算价比例（0–1） */
    private BigDecimal capRatio;

    private String paidAt;

    private String verifiedAt;

    private String refundDueAt;

    private String refundedAt;

    /** 退还利息（万元）=金额×0.0005，四位 */
    private BigDecimal interest;

    private String status;

    private String forfeitReason;

    @JsonIgnore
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