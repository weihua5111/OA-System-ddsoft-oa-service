package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按「人 × 月」聚合的金额与计数（BP-05a-2 业绩提成用）。
 *
 * <p>20261031-chenweihua：提成是「某个人某个月」的行粒度 ——
 * 原型《业绩提成》的「时间」列写的就是月份（2019-04），
 * 而现有的 {@link CrmOwnerAmountStat} 只按人聚合，没有月份维度，
 * 所以这里单独一个聚合对象，不能拿它硬凑。
 */
@Data
public class CrmOwnerMonthlyStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id（雪花 id） */
    private Long ownerId;

    /** 归属人姓名（业务单据上冗余的姓名，可能与员工档案不一致） */
    private String ownerName;

    /** 月份，格式 yyyy-MM */
    private String period;

    /** 金额合计 */
    private BigDecimal amount;

    /** 单据条数 */
    private Long count;
}
