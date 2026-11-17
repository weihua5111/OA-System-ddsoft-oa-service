package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价格变更审核入参（契约 03 卷 §3.4 POST /partner/pricebook/change/review）。
 * 20261116-chenweihua：与续期审核不同，价盘变更审核无「审批人≠申请人」守卫（demo 真源口径）；
 * approvedAt 服务端置当前日期。
 */
@Data
public class PartnerPriceChangeReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 变更申请 id（必带） */
    private Long changeId;

    /** 是否通过（必带） */
    private Boolean approved;

    /** 审批人展示名（缺省取当前登录人展示名） */
    private String approver;

    /** 审批意见（必填，留痕不能为空） */
    private String opinion;
}
