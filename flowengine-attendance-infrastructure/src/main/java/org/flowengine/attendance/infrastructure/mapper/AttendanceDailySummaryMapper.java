package org.flowengine.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.attendance.infrastructure.persistence.po.AttendanceDailySummaryPO;

import java.util.List;

/**
 * 每日考勤汇总 Mapper
 */
@Mapper
public interface AttendanceDailySummaryMapper extends BaseMapper<AttendanceDailySummaryPO> {

    /**
     * 根据用户ID和日期查询
     */
    @Select("SELECT * FROM attendance_daily_summary WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_date = #{checkDate} LIMIT 1")
    AttendanceDailySummaryPO findByUserIdAndDate(@Param("userId") Long userId, @Param("checkDate") String checkDate);

    /**
     * 查询用户某时间段内的考勤汇总
     */
    @Select("SELECT * FROM attendance_daily_summary WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY check_date ASC")
    List<AttendanceDailySummaryPO> findByUserIdAndDateRange(@Param("userId") Long userId,
                                                             @Param("startDate") String startDate,
                                                             @Param("endDate") String endDate);

    /**
     * 查询部门某时间段内的考勤汇总
     */
    @Select("SELECT ads.* FROM attendance_daily_summary ads " +
            "INNER JOIN sys_user u ON ads.user_id = u.user_id " +
            "WHERE ads.del_flag = '0' AND u.del_flag = '0' " +
            "AND u.dept_id = #{deptId} " +
            "AND ads.check_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY ads.check_date ASC")
    List<AttendanceDailySummaryPO> findByDeptIdAndDateRange(@Param("deptId") Long deptId,
                                                             @Param("startDate") String startDate,
                                                             @Param("endDate") String endDate);
}