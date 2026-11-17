package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 计提兑现入参（契约 04 卷 §4.2 POST /partner/incentive/accrual/{id}/settle）。
 * 20261116-chenweihua：只有已确认（confirmed）的计提才能兑现；
 * 已兑现（paid/deducted）重复调用返回「该计提已兑现」（幂等）。
 */
@Data
public class PartnerAccrualSettleCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 兑付方式：deduct/cash（必填） */
    private String payoutType;
}