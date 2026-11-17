package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 提交整改入参（契约 05 卷 §5.7 POST /partner/audit/finding/{id}/rectify，真源 demo/audit.ts submitRectify）。
 * 20261116-chenweihua：id 走路径；note 整改措施说明必填。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditRectifyCmd {

    /** 整改措施说明（必填） */
    private String note;
}