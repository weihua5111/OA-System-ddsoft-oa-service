package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.OutsideCheckInRecordPO;

import java.util.List;

/**
 * 外勤打卡记录 Mapper
 */
@Mapper
public interface OutsideCheckInRecordMapper extends BaseMapper<OutsideCheckInRecordPO> {

    /**
     * 根据用户ID查询外勤打卡记录
     */
    @Select("SELECT * FROM attendance_outside_checkin WHERE del_flag = '0' AND user_id = #{userId}")
    List<OutsideCheckInRecordPO> findByUserId(@Param("userId") Long userId);

    /**
     * 查询用户某时间段内的外勤打卡记录
     */
    @Select("SELECT * FROM attendance_outside_checkin WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND check_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY check_date ASC, check_time ASC")
    List<OutsideCheckInRecordPO> findByUserIdAndDateRange(@Param("userId") Long userId,
                                                          @Param("startDate") String startDate,
                                                          @Param("endDate") String endDate);
}