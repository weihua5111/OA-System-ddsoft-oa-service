package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 配额占用入参（契约 04 卷 §4.6.3 POST /partner/quota/occupy，双闸）。
 * 20261116-chenweihua：按 quotaId+orderNo 幂等；校验收集全部问题不 early-return，
 * 外壳「占用被拦截：{逐条原因}」。
 */
@Data
public class PartnerQuotaOccupyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额 id（必填） */
    private Long quotaId;

    /** 占用金额（万元，必须 > 0） */
    private BigDecimal amount;

    /** 提货单号（必填） */
    private String orderNo;
}