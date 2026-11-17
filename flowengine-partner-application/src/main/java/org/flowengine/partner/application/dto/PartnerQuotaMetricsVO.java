package org.flowengine.partner.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 配额顶部 KPI 出参（契约 04 卷 §4.6.1 GET /partner/quota/metrics，demo quotaMetrics 同源）。
 * 20261116-chenweihua：overCount 统计全部配额 ratio>1（不限 status）；
 * warnCount 仅 active 且 0.8<=ratio<=1；usedTotal/limitTotal 仅 active 合计（scale1）；
 * usedRatio = 原始合计比值 scale4（limitTotal<=0 时 0）；
 * creditUsed/creditLimit 按 distinct 伙伴的生效配额占用合计 / 生效授权授信合计（scale1）。
 */
@Data
public class PartnerQuotaMetricsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额总数 */
    private long total;

    /** 生效配额数 */
    private long activeCount;

    /** 冻结配额数 */
    private long frozenCount;

    /** 超额条数（全部配额 ratio>1） */
    private long overCount;

    /** 接近上限条数（active 且 0.8<=ratio<=1） */
    private long warnCount;

    /** 生效配额已占用合计（万元，scale1） */
    private BigDecimal usedTotal;

    /** 生效配额上限合计（万元，scale1） */
    private BigDecimal limitTotal;

    /** 总占用率（scale4；上限合计 <=0 时 0） */
    private BigDecimal usedRatio;

    /** 伙伴授信占用合计（万元，scale1） */
    private BigDecimal creditUsed;

    /** 伙伴授信额度合计（万元，scale1） */
    private BigDecimal creditLimit;
}