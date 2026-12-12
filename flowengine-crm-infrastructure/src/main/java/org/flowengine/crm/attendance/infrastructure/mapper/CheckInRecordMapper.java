package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.CheckInRecordPO;

import java.util.List;

/**
 * 打卡记录 Mapper
 */
@Mapper
public interface CheckInRecordMapper extends BaseMapper<CheckInRecordPO> {

    /**
     * 根据用户ID和日期查询打卡记录
     */
    @Select("SELECT * FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_in_date = #{checkDate}")
    List<CheckInRecordPO> findByUserIdAndDate(@Param("userId") Long userId, @Param("checkDate") String checkDate);

    /**
     * 查询用户当天打卡：取「今日最新」一条（#31 补确定性排序）。
     * check_in_time 为 HH:mm:ss 字符串，字典序即时间序；同秒多条再按 id DESC 兜底。
     */
    @Select("SELECT * FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_in_date = #{checkDate} " +
            "ORDER BY check_in_time DESC, id DESC LIMIT 1")
    CheckInRecordPO findTodayCheckIn(@Param("userId") Long userId, @Param("checkDate") String checkDate);

    /**
     * 查询用户当天指定类型打卡：取该类型「今日最早」一条（#31 补确定性排序）。
     * 业务上调用方（下班打卡）用它取上班首卡做出勤判定，应以最早一次为准；
     * 同秒多条再按 id ASC 兜底。
     */
    @Select("SELECT * FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_in_date = #{checkDate} " +
            "AND check_in_type = #{checkInType} " +
            "ORDER BY check_in_time ASC, id ASC LIMIT 1")
    CheckInRecordPO findTodayCheckInByType(@Param("userId") Long userId,
                                           @Param("checkDate") String checkDate,
                                           @Param("checkInType") String checkInType);

    /**
     * 查询用户某时间段内的打卡记录
     */
    @Select("SELECT * FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_in_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY check_in_date ASC, check_in_time ASC")
    List<CheckInRecordPO> findByUserIdAndDateRange(@Param("userId") Long userId,
                                                    @Param("startDate") String startDate,
                                                    @Param("endDate") String endDate);

    /**
     * 查询部门某时间段内的打卡记录
     */
    @Select("SELECT * FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND dept_id = #{deptId} AND check_in_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY user_id ASC, check_in_date ASC, check_in_time ASC")
    List<CheckInRecordPO> findByDeptIdAndDateRange(@Param("deptId") Long deptId,
                                                    @Param("startDate") String startDate,
                                                    @Param("endDate") String endDate);

    /**
     * 检查是否已打卡
     */
    @Select("SELECT COUNT(1) > 0 FROM attendance_checkin_record WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_in_date = #{checkDate}")
    boolean existsByUserIdAndDate(@Param("userId") Long userId, @Param("checkDate") String checkDate);
}