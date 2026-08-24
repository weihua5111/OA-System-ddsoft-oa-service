package org.flowengine.admin.application.market.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单统计VO
 *
 * @author ChenWeihua
 */
@Data
public class OrderStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long totalCount;

    private BigDecimal totalAmount;

    private Long paidCount;

    private BigDecimal paidAmount;

    private Long completedCount;

    private BigDecimal completedAmount;

    private Long refundedCount;

    private BigDecimal refundedAmount;

    private Long pendingCount;

    private Long closedCount;

    private LocalDateTime startDate;

    private LocalDateTime endDate;
}