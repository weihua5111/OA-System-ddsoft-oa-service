package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 登记回收项入参（契约 05 卷 §5.8 POST /partner/exit/recovery，真源 demo/exit.ts RecoveryInput）。
 * 20261116-chenweihua：exitId/type/name/quantity/amount/note；缺省 status=pending，partnerId 借父案件派生。
 * quantity 正整数；amount 万元≥0。
 */
@Data
@Accessors(chain = true)
public class PartnerRecoveryCmd {

    /** 所属退出案件 id（必填） */
    private Long exitId;

    /** 回收类型 recovery_type：inventory/asset/tooling/document（必填） */
    private String type;

    /** 回收项名称（必填） */
    private String name;

    /** 数量（正整数） */
    private Integer quantity;

    /** 金额（万元，≥0） */
    private BigDecimal amount;

    /** 备注（可选） */
    private String note;
}