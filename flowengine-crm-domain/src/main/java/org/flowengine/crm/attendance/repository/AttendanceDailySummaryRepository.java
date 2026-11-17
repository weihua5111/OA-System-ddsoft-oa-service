package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceDailySummary;

import java.util.List;

/**
 * 每日考勤汇总仓储接口
 */
public interface AttendanceDailySummaryRepository {

    /**
     * 根据ID查询
     */
    AttendanceDailySummary findById(Long id);

    /**
     * 根据用户ID和日期查询
     */
    AttendanceDailySummary findByUserIdAndDate(Long userId, String checkDate);

    /**
     * 查询用户某时间段内的考勤汇总
     */
    List<AttendanceDailySummary> findByUserIdAndDateRange(Long userId, String startDate, String endDate);

    /**
     * 查询部门某时间段内的考勤汇总
     */
    List<AttendanceDailySummary> findByDeptIdAndDateRange(Long deptId, String startDate, String endDate);

    /**
     * 20261031-chenweihua 管理端全员考勤统计用：一次查回区间内的每日汇总。
     *
     * <p>注意本方法不按部门过滤：attendance_daily_summary 没有 dept_id，
     * 按部门筛选只能先由打卡明细里的 dept_id 定出人员，再从返回的行里挑这些人的 ——
     * 所以这里只按日期区间与行数上限取数。</p>
     *
     * @param userId 用户ID，为空表示不限人员
     * @param startDate 开始日期 yyyy-MM-dd（含），为空表示不限
     * @param endDate 结束日期 yyyy-MM-dd（含），为空表示不限
     * @param limit 行数上限
     * @return 命中上限内的每日汇总（按人员、日期升序）
     */
    List<AttendanceDailySummary> findByDateRangeForStatistics(Long userId, String startDate, String endDate, int limit);

    /**
     * 保存考勤汇总
     */
    void save(AttendanceDailySummary summary);

    /**
     * 更新考勤汇总
     */
    void update(AttendanceDailySummary summary);

    /**
     * 批量保存考勤汇总
     */
    void saveAll(List<AttendanceDailySummary> summaries);
}