package org.flowengine.hr.domain.attendance.repository;

import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.common.PageResult;

import java.time.LocalDate;
import java.util.List;

/**
 * 考勤日汇总仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）。契约 date 映射 work_date 列。
 */
public interface HrAttendanceDailyRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrAttendanceDaily selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrAttendanceDaily> selectPage(int pageNum, int pageSize, HrAttendanceDaily condition);

    /** 新增，返回主键 */
    Long insert(HrAttendanceDaily entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrAttendanceDaily entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /** 查员工某日汇总（只查未删除；每人每日一条语义，LIMIT 1 + id 倒序 tie-breaker），不存在返回 null */
    HrAttendanceDaily selectByUserDate(Long userId, LocalDate workDate);

    /**
     * 查员工日期区间内的日汇总（work_date 在 [from, to] 闭区间，只查未删除），
     * 按 work_date 升序 + id 升序稳定排序。20261117-chenweihua：T5 月报刷新按月取日明细的区间查询。
     */
    List<HrAttendanceDaily> selectByUserDateRange(Long userId, LocalDate from, LocalDate to);
}
