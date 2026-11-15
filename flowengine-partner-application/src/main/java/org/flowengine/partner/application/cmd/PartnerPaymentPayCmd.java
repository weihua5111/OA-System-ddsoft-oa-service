package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 付款确认入参（契约 02 卷 §2.4 POST /partner/settlement/payment/pay）。
 *
 * <p>requestId 兼容 id 两种命名（requestId 优先）。付款确认意见必填；
 * 确认后付款申请置 paid 并回写发票状态 paid。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerPaymentPayCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 付款申请 id（必带） */
    private Long requestId;
    /** 付款申请 id（兼容命名） */
    private Long id;
    /** 付款确认意见（必填） */
    private String opinion;
}