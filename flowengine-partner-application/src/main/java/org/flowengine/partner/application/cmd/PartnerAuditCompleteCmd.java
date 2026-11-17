package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 完成审核入参（契约 05 卷 §5.7 POST /partner/audit/{id}/complete，真源 demo/audit.ts CompleteAuditInput）。
 * 20261116-chenweihua：id 走路径；score 0–100 必填、conclusion 必填。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditCompleteCmd {

    /** 审核得分 0–100（必填） */
    private BigDecimal score;

    /** 审核结论（必填） */
    private String conclusion;
}