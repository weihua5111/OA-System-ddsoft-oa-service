package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价格保护审批/结算入参（契约 04 卷 §4.3 POST /partner/priceProtection/{id}/settle）。
 * 20261116-chenweihua：status 仅 approved/rejected/settled；
 * 已结算（settled）重复调用返回明确 msg（幂等，不重复抵扣）；opinion 落附加列。
 */
@Data
public class PartnerProtectionSettleCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 目标状态：approved/rejected/settled（必填） */
    private String status;

    /** 审批意见（可选） */
    private String opinion;
}