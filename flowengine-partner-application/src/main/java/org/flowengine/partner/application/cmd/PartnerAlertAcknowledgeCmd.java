package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 认领告警入参（契约 05 卷 §5.7 POST /partner/audit/alert/{id}/acknowledge，真源 demo/audit.ts acknowledgeAlert）。
 * 20261116-chenweihua：id 走路径；handler 认领人必填。
 */
@Data
@Accessors(chain = true)
public class PartnerAlertAcknowledgeCmd {

    /** 认领人（必填） */
    private String handler;
}