package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按成员分组的线索漏斗聚合结果。
 *
 * <p>20261031-chenweihua：排行榜的「线索转化率」要两个数相除 ——
 * 新增线索数与已转客户数。取数层只负责把两个数取回来，
 * 转化率在应用层算（取数层不碰派生指标是这一层的分工）。
 */
@Data
public class CrmOwnerLeadFunnelStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 新增线索数 */
    private Long newLeadCount;

    /** 已转客户数 */
    private Long convertedCount;
}
