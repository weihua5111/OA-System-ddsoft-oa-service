package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 三单匹配结果（契约 02 卷 §2.4 / 附录 A.100.2 MatchResult，真源 demo/settlement.ts matchResult）。
 *
 * <p>数量对收货、单价与税率对 PO；应计含税金额基准取收货数量。
 * 前端只展示结论，不自己算。金额万元、比率 0–1、差值保留 4 位。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerMatchResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private BigDecimal poQty;
    private BigDecimal receiptQty;
    private BigDecimal invoiceQty;
    /** 数量差异 = 发票数量 − 收货数量 */
    private BigDecimal qtyDiff;
    private BigDecimal poUnitPrice;
    private BigDecimal invoiceUnitPrice;
    /** 单价差异 = 发票单价 − PO 单价 */
    private BigDecimal priceDiff;
    private BigDecimal poTaxRate;
    private BigDecimal invoiceTaxRate;
    /** 税率差异 = 发票税率 − PO 税率 */
    private BigDecimal taxDiff;
    /** 应计含税金额（万元）= 收货数量 × PO 单价 × (1 + PO 税率) */
    private BigDecimal expectedAmount;
    /** 差额（万元）= 发票含税金额 − 应计含税金额 */
    private BigDecimal diffAmount;
    private Boolean hasDiff;
}