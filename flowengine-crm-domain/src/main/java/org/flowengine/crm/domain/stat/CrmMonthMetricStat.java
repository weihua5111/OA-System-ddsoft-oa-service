package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按月的一组业务聚合。
 *
 * <p>20261031-chenweihua：BP-13 的三个聚合端点（客户成交率分析 / 业务综合统计 /
 * 业务增长统计）全部是「按月 + 按指标」的口径，
 * 所以取数层统一按月出一行（月份 + 金额 + 数量），
 * 指标之间只在「取哪张表的哪一列」上不同 —— 派生（增长率、占比）都在应用层算。
 */
@Data
public class CrmMonthMetricStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计月份（yyyy-MM） */
    private String month;

    /** 金额合计（该指标没有金额口径时为 0） */
    private BigDecimal amount;

    /** 数量合计 */
    private Long count;
}
