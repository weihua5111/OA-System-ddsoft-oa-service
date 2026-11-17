package org.flowengine.hr.domain.attendance.repository;

import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 考勤月报仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）。锁定后禁改由规则层把关，仓储不重复裁决。
 */
public interface HrAttendanceMonthlyRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrAttendanceMonthly selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrAttendanceMonthly> selectPage(int pageNum, int pageSize, HrAttendanceMonthly condition);

    /** 新增，返回主键 */
    Long insert(HrAttendanceMonthly entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrAttendanceMonthly entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /** 查员工某月月报（month 'yyyy-MM'；部分唯一索引保证至多一条，只查未删除），不存在返回 null */
    HrAttendanceMonthly selectByUserMonth(Long userId, String month);
}
