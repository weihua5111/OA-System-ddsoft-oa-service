package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按成员分组的业绩聚合结果。
 * 20261026-chenweihua：排名与业绩完成度共用这一行 ——
 * 两者的差别只是「按金额排」还是「按单量排」，把两套字段各写一遍会让口径悄悄跑偏。
 */
@Data
public class CrmOwnerAmountStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 金额合计 */
    private BigDecimal amount;

    /** 单据数 */
    private Long count;
}
