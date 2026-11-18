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
 * 激励计提单（契约 04 卷通用资源 incentiveAccrual / 附录 A.51，真源 demo/incentive.ts IncentiveAccrual）。
 * 20261116-chenweihua：owner 档独立归属；由计提引擎生成，confirm/settle 动作经专项族 incentive。
 */
@Data
@Accessors(chain = true)
public class FePartnerIncentiveAccrual implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long policyId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 期间 yyyy-MM */
    private String period;

    /** 计提基数（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal baseAmount;

    /** 计提金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal accrualAmount;

    /** partner_accrual_payout_status：accrued / confirmed / deducted / paid */
    private String payoutStatus;

    /** partner_payout_type：deduct / cash */
    private String payoutType;

    /** 计提时间 yyyy-MM-dd */
    private String calcTime;

    /** 命中说明（引擎生成的可读计算过程） */
    private String hitNote;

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
