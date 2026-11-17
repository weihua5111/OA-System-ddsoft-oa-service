package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 终端动销订单动作入参（契约 03 卷 §3.3 ship / receive / return 共用）。
 * 20261116-chenweihua：return 原因必填（动销口径追溯）；ship / receive 不收原因。
 */
@Data
public class PartnerSelloutActionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 终端动销订单 id（必带） */
    private Long id;

    /** 退货原因（return 必填） */
    private String reason;
}
