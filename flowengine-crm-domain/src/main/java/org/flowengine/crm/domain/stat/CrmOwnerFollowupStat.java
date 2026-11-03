package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按成员分组的跟进聚合结果。
 *
 * <p>20261031-chenweihua：排行榜的「跟进次数」统计条上有「跟进次数 / 拜访次数 / 签到次数」三项，
 * 其中拜访是跟进记录里 follow_type = visit 的一种，
 * 所以两个数来自同一张表，一次取回，应用层不再回查。
 */
@Data
public class CrmOwnerFollowupStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 跟进总次数 */
    private Long followupCount;

    /** 拜访次数（跟进类型 = 到访） */
    private Long visitCount;
}
