package org.flowengine.hr.domain.core.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;

import java.util.List;

/**
 * 薪资沿革仓储端口。
 * 20261117-chenweihua：<b>只写不改</b> —— 端口刻意不提供 update/delete，从分层上杜绝留痕被改写。
 * 查询永远带 del_flag='0' 过滤（不用 @TableLogic）。
 */
public interface HrSalaryHistoryRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrSalaryHistory selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrSalaryHistory> selectPage(int pageNum, int pageSize, HrSalaryHistory condition);

    /** 追加留痕（只增不改），返回主键 */
    Long append(HrSalaryHistory entity);

    /** 查员工薪资沿革（只查未删除，按 effect_date 升序 + id 升序） */
    List<HrSalaryHistory> selectByUserId(Long userId);
}
