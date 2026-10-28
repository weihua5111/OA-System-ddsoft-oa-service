package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按销售阶段分组的聚合结果。
 * 20261026-chenweihua：一行 = 一个阶段，阶段之间的转化率由应用层算 ——
 * 相邻阶段的比率依赖两个阶段的数量，拆到取数层算就得把上一个阶段也传进去，
 * 那是应用层的编排职责。
 */
@Data
public class CrmStageStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 阶段编码 */
    private String stage;

    /** 该阶段商机数 */
    private Long count;

    /** 该阶段商机金额合计 */
    private BigDecimal amount;

    /**
     * 该阶段按赢率加权后的概率金额。
     * 20261027-chenweihua：漏斗分析页要同时看「预计销售金额」与「概率金额」，
     * 口径与销售预测保持一致（金额 × 赢率），两页的数字对得上才算同一套算法。
     */
    private BigDecimal probabilityAmount;
}
