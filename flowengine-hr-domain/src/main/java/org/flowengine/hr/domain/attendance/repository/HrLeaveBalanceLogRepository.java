package org.flowengine.hr.domain.attendance.repository;

import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.common.PageResult;

/**
 * 假期余额账本仓储端口。
 * 20261117-chenweihua：<b>只写不改</b> —— 端口刻意不提供 update/delete，从分层上杜绝账本被改写（照 B0 log 口径）。
 * 查询永远带 del_flag='0' 过滤（不用 @TableLogic）。
 */
public interface HrLeaveBalanceLogRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrLeaveBalanceLog selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrLeaveBalanceLog> selectPage(int pageNum, int pageSize, HrLeaveBalanceLog condition);

    /** 追加账目（只增不改），返回主键 */
    Long append(HrLeaveBalanceLog entity);
}
