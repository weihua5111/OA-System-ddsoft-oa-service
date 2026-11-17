package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceLogCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceLogQuery;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.common.PageResult;

/**
 * 假期余额账本应用服务接口（hr_leave_balance_log 只增不改不删，仅 create+page，照 B0 只增三表口径）。
 * 20261117-chenweihua：amount 恒正数（方向由 kind 表达）；操作人服务端取登录人（防伪造）；
 * 契约 time 映射 logTime 列。
 */
public interface HrLeaveBalanceLogApplicationService {

    /** 分页列表（按创建时间倒序，pageSize 上限 500） */
    PageResult<HrLeaveBalanceLog> page(int pageNum, int pageSize, HrLeaveBalanceLogQuery query);

    /** 追加一条账目（只增不改），返回主键 */
    Long create(HrLeaveBalanceLogCmd cmd);
}
