package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订单变更审批入参（契约 02 卷 §2.3 POST /partner/fulfillment/order/change/review）。
 * approved=true 通过并回写订单，false 驳回。opinion 为审批意见（可选）。
 */
@Data
public class PartnerOrderChangeReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long changeId;
    private Boolean approved;
    /** 审批意见（可选） */
    private String opinion;
}
