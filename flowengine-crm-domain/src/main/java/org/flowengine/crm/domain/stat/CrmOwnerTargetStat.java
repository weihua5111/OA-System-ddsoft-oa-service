package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按成员分组的业绩目标聚合结果。
 * 20261026-chenweihua：目标额单独一组，不与完成额混在一行 ——
 * 目标表与订单表是两套数据，取数层分别聚合后再按人合并，
 * 合并动作放应用层，分组口径不一致时能一眼看出是哪一侧缺人。
 */
@Data
public class CrmOwnerTargetStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 目标金额合计 */
    private BigDecimal targetAmount;
}
