package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱成交趋势点（契约 06 卷 §6.7，附录 A TrendPoint）。
 * 20261117-chenweihua：按定标月份（approvedAt yyyy-MM）聚合 count/amount，月份升序。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class TrendPoint {

    private String month;
    private Integer count = 0;
    private BigDecimal amount = BigDecimal.ZERO;
}