package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 配额释放入参（契约 04 卷 §4.6.4 POST /partner/quota/release）。
 * 20261116-chenweihua：必须写原因与关联单号（退货/取消单）；释放额不得超过已占用。
 */
@Data
public class PartnerQuotaReleaseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额 id（必填） */
    private Long quotaId;

    /** 释放金额（万元，必须 > 0） */
    private BigDecimal amount;

    /** 关联单号（必填，退货/取消单） */
    private String orderNo;

    /** 释放原因（必填） */
    private String reason;
}