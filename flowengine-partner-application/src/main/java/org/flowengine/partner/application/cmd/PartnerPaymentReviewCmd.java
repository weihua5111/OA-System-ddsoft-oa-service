package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 付款复核入参（契约 02 卷 §2.4 POST /partner/settlement/payment/review）。
 *
 * <p>requestId 兼容 id 两种命名（requestId 优先）。复核意见必填。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerPaymentReviewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 付款申请 id（必带） */
    private Long requestId;
    /** 付款申请 id（兼容命名） */
    private Long id;
    /** 复核意见（必填） */
    private String opinion;
}