package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 授权续期审核入参（契约 03 卷 §3.2 POST /partner/authorization/renewal/review）。
 * 20261116-chenweihua：复核人不得等于申请人（服务层守卫）；
 * reviewedAt 服务端置当前日期。
 */
@Data
public class PartnerAuthRenewalReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 续期申请 id（必带） */
    private Long renewalId;

    /** 是否通过（必带） */
    private Boolean approved;

    /** 复核人展示名（缺省取当前登录人展示名） */
    private String reviewer;

    /** 审批意见（必填，留痕不能为空） */
    private String opinion;
}
