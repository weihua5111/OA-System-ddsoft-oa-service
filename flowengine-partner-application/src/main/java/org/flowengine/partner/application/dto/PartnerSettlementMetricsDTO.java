package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 发票对账域指标卡（契约 02 卷 §2.4 / 附录 A.100.2 SettlementMetrics，
 * 真源 demo/settlement.ts settlementMetrics）。
 *
 * <p>差异率 = 差异待处理发票数 ÷ 发票总数；对账及时率 = 开票后 5 天内完成处理的发票数
 * ÷ 已完成对账（matched/posted/paid）的发票数；本期口径为自然月。比率 0–1 保留 4 位、金额万元 2 位。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerSettlementMetricsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer invoiceCount;
    private Integer pendingMatchCount;
    private Integer diffCount;
    /** 差异率（0–1） */
    private BigDecimal diffRate;
    /** 对账及时率（0–1） */
    private BigDecimal reconcileTimelyRate;
    /** 待付款金额（万元，含税应付 − 抵扣合计） */
    private BigDecimal pendingPayAmount;
    /** 本期已付金额（万元） */
    private BigDecimal paidPeriodAmount;
    /** 累计已付金额（万元） */
    private BigDecimal paidTotalAmount;
    private Integer overdueInvoiceCount;
    private Integer duplicateInvoiceCount;
}