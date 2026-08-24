package org.flowengine.attendance.domain.repository;

import org.flowengine.attendance.domain.model.entity.AttendanceDailySummary;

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