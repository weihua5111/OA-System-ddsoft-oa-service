package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 取消审核入参（契约 05 卷 §5.7 POST /partner/audit/{id}/cancel，真源 demo/audit.ts cancelAudit）。
 * 20261116-chenweihua：id 走路径；reason 必填。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditCancelCmd {

    /** 取消原因（必填） */
    private String reason;
}