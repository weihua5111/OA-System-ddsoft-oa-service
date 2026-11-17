package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceDailySummaryPO;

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

    /**
     * 20261031-chenweihua：管理端全员考勤统计用，一次查回区间内的每日汇总（可限定人员）。
     *
     * <p>这里**必须用 SELECT \***，不能让 MyBatis-Plus 生成显式列清单 ——
     * attendance_daily_summary 有一列叫 absent，而 "absent" 是 jsqlparser 5.2 的保留字。
     * MyBatis-Plus 的租户拦截器会用 jsqlparser 解析每一条 SQL，
     * SQL 里只要出现未加引号的 absent，解析就失败，接口直接 500：
     * "Encountered unexpected token: "," ",""。
     * SELECT \* 不出现这个 token，上面三个既有方法都是这么写的。</p>
     *
     * <p>日期与人员都用 COALESCE 兜底：比较的两边都是表里的列，
     * 参数为 null 时该条件恒真（等价于不限），不用在 SQL 里写两条分支；
     * 顺带解决了 PostgreSQL 「参数类型无法推断」的问题（参数不再是裸比较的一边）。</p>
     */
    @Select("SELECT * FROM attendance_daily_summary WHERE del_flag = '0' " +
            "AND check_date >= COALESCE(CAST(#{startDate} AS varchar), check_date) " +
            "AND check_date <= COALESCE(CAST(#{endDate} AS varchar), check_date) " +
            "AND user_id = COALESCE(#{userId}, user_id) " +
            "ORDER BY user_id ASC, check_date ASC " +
            "LIMIT #{limit}")
    List<AttendanceDailySummaryPO> findByDateRangeForStatistics(@Param("userId") Long userId,
                                                                 @Param("startDate") String startDate,
                                                                 @Param("endDate") String endDate,
                                                                 @Param("limit") int limit);
}