package org.flowengine.hr.application.attendance.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 假期余额列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrLeaveBalanceQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 假期类型 id（精确） */
    private Long leaveTypeId;

    /** 额度年度（精确） */
    private Integer year;
}
