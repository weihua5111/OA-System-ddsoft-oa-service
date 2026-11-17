package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 登记发现项入参（契约 05 卷 §5.7 POST /partner/audit/finding，真源 demo/audit.ts FindingInput）。
 * 20261116-chenweihua：auditId/severity/category/description/owner；partnerId 借父审核派生，
 * status=open、openedAt=今日、dueDate=今日+RECTIFY_DAYS[severity]、编号均后端生成。
 */
@Data
@Accessors(chain = true)
public class PartnerAuditFindingCmd {

    /** 所属审核计划 id（必填） */
    private Long auditId;

    /** 严重度 finding_severity：major/minor/observation（必填，决定整改时限） */
    private String severity;

    /** 分类 finding_category：quality/process/compliance/safety/environment（必填） */
    private String category;

    /** 发现项描述（必填） */
    private String description;

    /** 整改责任人（必填） */
    private String owner;
}