package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 激励计提台账新增/修改入参（契约 04 卷专项族 incentive / 附录 A.51，owner 档）。
 * 20261116-chenweihua：常规新增/修改走通用 CRUD（运维修正口径）；
 * 计提生成走 run 动作、确认/兑现走 confirm/settle 动作。
 * payoutStatus 四值 accrued/confirmed/paid/deducted，缺省 accrued；payoutType 缺省 deduct。
 */
@Data
public class PartnerIncentiveAccrualCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 政策 id（必填） */
    private Long policyId;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 计提期间 yyyy-MM（必填） */
    private String period;

    /** 计提基数（万元或件，缺省 0） */
    private BigDecimal baseAmount;

    /** 计提金额（万元，缺省 0） */
    private BigDecimal accrualAmount;

    /** 兑付状态：accrued/confirmed/paid/deducted，缺省 accrued */
    private String payoutStatus;

    /** 兑付方式：deduct/cash，缺省 deduct */
    private String payoutType;

    /** 计提日期 yyyy-MM-dd（必填） */
    private String calcTime;

    /** 命中说明（缺省空串） */
    private String hitNote;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}