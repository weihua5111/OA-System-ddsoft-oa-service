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
 * 激励交易流水（契约 04 卷通用资源 incentiveTxn / 附录 A.50，真源 demo/incentive.ts IncentiveTxn）。
 * 20261116-chenweihua：owner 档独立归属；计提引擎按 txnType+period 取数。
 */
@Data
@Accessors(chain = true)
public class FePartnerIncentiveTxn implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 交易类型（A.50 BaseType|'invoice'）：sell_in / sell_out / invoice */
    private String txnType;

    /** 期间 yyyy-MM */
    private String period;

    private String product;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer qty;

    /** 金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 交易日期 yyyy-MM-dd */
    private String txnDate;

    /** 来源单据号 */
    private String sourceDoc;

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
