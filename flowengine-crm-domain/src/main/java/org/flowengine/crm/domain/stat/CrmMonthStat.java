package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按月份分组的聚合结果。
 * 20261026-chenweihua：月份在取数层就折成 yyyy-MM ——
 * 按日期分组会一天一行，一年三百多行既撑爆分组上限，前端还要再折一次月。
 */
@Data
public class CrmMonthStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 月份，格式 yyyy-MM */
    private String month;

    /** 预计成交金额 */
    private BigDecimal forecastAmount;

    /**
     * 该月预计成交的商机数。
     * 20261027-chenweihua：销售预测分析页要「时间 / 商机数量 / 预计销售金额 / 概率金额」四列，
     * 少了数量这一列就只能看金额分布，看不出「金额高是因为单价高还是因为单子多」。
     */
    private Long count;

    /** 按赢率加权后的概率金额 */
    private BigDecimal probabilityAmount;
}
