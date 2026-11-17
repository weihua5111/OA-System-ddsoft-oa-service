package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 退出前置检查清单项（契约 05 卷 §5.8 GET /partner/exit/{id}/checklist → R&lt;ExitCheckItem[]&gt;，
 * 真源 demo/governance.ts ExitCheckItem 逐字）。
 * 20261116-chenweihua：派生视图对象，不落库 —— 7 项 partner 级跨域聚合（order/invoice/incentive/
 * sensitive/review/kyb/qbr），任一项 blocked=true 则案件不可批准退出。
 */
@Data
@Accessors(chain = true)
public class PartnerExitCheckItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 检查项编码：order/invoice/incentive/sensitive/review/kyb/qbr */
    private String code;

    /** 检查项中文名称 */
    private String label;

    /** 阻塞退出：存在未清事项时为 true */
    private Boolean blocked;

    /** 明细说明（含笔数 / 金额 / 单号等） */
    private String detail;
}