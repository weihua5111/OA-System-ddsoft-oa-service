package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 敏感变更审批入参（契约 01 卷 §1.3 POST /partner/sensitiveChange/approve / reject 共用）。
 * 20261116-chenweihua：校验序 approver 空 → approver==submitter（双人复核）→ status!=pending；
 * reject 追加 reason 必填。reason 仅 reject 使用，approve 忽略。
 */
@Data
public class PartnerSensitiveReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 审批人姓名（必填，不得与申请人相同） */
    private String approver;

    /** 驳回原因（reject 必填，落 remark 留痕） */
    private String reason;
}