package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 假期余额账本列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：流水抽屉按 balanceId 倒序（前端 leave-balance-logs 口径）。
 */
@Data
@Accessors(chain = true)
public class HrLeaveBalanceLogQuery {

    /** 所属余额 id（精确） */
    private Long balanceId;

    /** 账目类型：grant / deduct / freeze / unfreeze / settle（精确） */
    private String kind;

    /** 来源单据标识（精确） */
    private String sourceDoc;
}
