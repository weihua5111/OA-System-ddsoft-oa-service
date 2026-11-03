package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按成员分组的业务数量聚合结果。
 *
 * <p>20261031-chenweihua：排行榜的「线索数量 / 商机数量 / 客户数量 / 订单数量」是四个并列口径，
 * 拆成四个查询会让应用层做四次拼表 —— 放在一行里由应用层直接填，
 * 少一次往返，也少一次「四份数据对不上号」的机会。
 */
@Data
public class CrmOwnerBizCountStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 线索数量 */
    private Long leadCount;

    /** 商机数量 */
    private Long opportunityCount;

    /** 客户数量 */
    private Long customerCount;

    /** 订单数量 */
    private Long orderCount;
}
