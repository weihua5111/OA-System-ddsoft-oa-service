package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupPO;

/**
 * 考勤组 Mapper
 */
@Mapper
public interface AttendanceGroupMapper extends BaseMapper<AttendanceGroupPO> {

    /**
     * 根据时间段查询考勤组
     */
    @Select("SELECT * FROM attendance_group WHERE del_flag = '0' " +
            "AND enable = '1' " +
            "AND #{currentTime} >= start_time " +
            "AND #{currentTime} <= end_time " +
            "LIMIT 1")
    AttendanceGroupPO findByTimeRange(@Param("currentTime") String currentTime);

    /**
     * 检查时间是否冲突
     */
    @Select("SELECT COUNT(1) > 0 FROM attendance_group WHERE del_flag = '0' " +
            "AND ((start_time <= #{endTime} AND end_time >= #{startTime}) " +
            "AND (#{excludeId} IS NULL OR id != #{excludeId}))")
    boolean existsTimeConflict(@Param("startTime") String startTime,
                                @Param("endTime") String endTime,
                                @Param("excludeId") Long excludeId);
}