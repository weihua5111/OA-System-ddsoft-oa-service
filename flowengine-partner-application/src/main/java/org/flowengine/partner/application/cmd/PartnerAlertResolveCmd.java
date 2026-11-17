package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 解除告警入参（契约 05 卷 §5.7 POST /partner/audit/alert/{id}/resolve，真源 demo/audit.ts ResolveInput）。
 * 20261116-chenweihua：id 走路径；handler 处理人必填、note 解除说明必填。
 */
@Data
@Accessors(chain = true)
public class PartnerAlertResolveCmd {

    /** 处理人（必填） */
    private String handler;

    /** 解除说明（必填） */
    private String note;
}