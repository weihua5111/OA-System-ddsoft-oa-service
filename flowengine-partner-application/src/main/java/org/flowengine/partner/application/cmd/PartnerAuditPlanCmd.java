package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 新建审核计划入参（契约 05 卷 §5.7 POST /partner/audit，真源 demo/audit.ts AuditInput）。
 * 20261116-chenweihua：partnerId/type/scope/plannedDate/auditor；缺省 status=planned，编号后端生成。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditPlanCmd {

    /** 被审核伙伴主档 id（必填） */
    private Long partnerId;

    /** 审核类型 audit_type：onsite/document/special（必填） */
    private String type;

    /** 审核范围（必填） */
    private String scope;

    /** 计划日期 yyyy-MM-dd（必填） */
    private String plannedDate;

    /** 审核员（必填） */
    private String auditor;
}