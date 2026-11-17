package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 驾驶舱规模总览（契约 06 卷 §6.7，附录 A OverviewMetrics）。
 * 20261117-chenweihua：上线集 published/registering/bidding；成交集 publicity/awarded/closed；
 * 报备集 draft/planning；金额万元 2 位；inProgressCount 阶段序号 0–7。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class OverviewMetrics {

    private Integer onlineCount = 0;
    private BigDecimal onlineAmount = BigDecimal.ZERO;
    private Integer dealCount = 0;
    private BigDecimal dealAmount = BigDecimal.ZERO;
    private Integer reportCount = 0;
    private BigDecimal reportAmount = BigDecimal.ZERO;
    private Integer buyerCount = 0;
    private Integer supplierCount = 0;
    private Integer expertCount = 0;
    private Integer inProgressCount = 0;
}