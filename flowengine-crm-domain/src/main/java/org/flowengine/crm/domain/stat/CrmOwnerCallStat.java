package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 按成员分组的通话聚合结果。
 *
 * <p>20261031-chenweihua：排行榜的「有效呼出」统计条上有「呼出次数 / 有效呼出 / 呼入次数」，
 * 表格上还有「呼入时长 / 有效时长」两列 ——
 * 五个数都来自通话记录表，一次分组取回。
 *
 * <p><b>口径</b>：呼出 = direction = out；有效呼出 = 呼出且 status = connected（接通）；
 * 呼入 = direction = in；有效时长 = 接通的呼出累计秒数。
 */
@Data
public class CrmOwnerCallStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id（通话记录的发起人） */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 呼出次数 */
    private Long outCount;

    /** 有效呼出次数（呼出且接通） */
    private Long validOutCount;

    /** 呼入次数 */
    private Long inCount;

    /** 呼入累计时长（秒） */
    private Long inDuration;

    /** 有效呼出累计时长（秒） */
    private Long validDuration;
}
