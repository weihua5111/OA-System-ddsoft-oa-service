package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 准入审核动作入参（契约 01 卷 §1.3：POST /partner/admission/review）。
 * 20261115-chenweihua：{ id, approved, opinion }。
 * opinion 必填（留痕）；驳回必须填意见。审核不带 version —— 动作内部用存量版本做乐观锁。
 */
@Data
public class PartnerAdmissionReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 准入申请 id */
    private Long id;

    /** true 通过 / false 驳回 */
    private Boolean approved;

    /** 审核意见（必填） */
    private String opinion;
}