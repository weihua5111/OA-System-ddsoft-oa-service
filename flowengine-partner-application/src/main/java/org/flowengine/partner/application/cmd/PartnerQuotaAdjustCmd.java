package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 配额上限调整入参（契约 04 卷 §4.6.6 POST /partner/quota/adjust）。
 * 20261116-chenweihua：新上限不能为负、不能低于已占用；写 change_log adjust 留痕。
 */
@Data
public class PartnerQuotaAdjustCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额 id（必填） */
    private Long quotaId;

    /** 新上限（万元） */
    private BigDecimal newLimit;
}