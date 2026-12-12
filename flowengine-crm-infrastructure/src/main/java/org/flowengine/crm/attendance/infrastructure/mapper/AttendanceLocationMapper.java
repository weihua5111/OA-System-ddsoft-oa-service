package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceLocationPO;

/**
 * 考勤地点 Mapper
 */
@Mapper
public interface AttendanceLocationMapper extends BaseMapper<AttendanceLocationPO> {

    /**
     * 查询用户关联的考勤地点。取证结论：attendance_location 表没有用户归属列，
     * 用户-地点归属落在 attendance_user.location_id（见 AttendanceUserPO），
     * 故经该关系表 JOIN 过滤，不臆造地点表用户列。
     * 多条归属时 ORDER BY l.id ASC LIMIT 1 取最小 id，保证取数确定（对齐旧「取第一条」意图）。
     */
    @Select("SELECT l.* FROM attendance_location l " +
            "JOIN attendance_user u ON u.location_id = l.id AND u.del_flag = '0' " +
            "WHERE l.del_flag = '0' AND u.user_id = #{userId} " +
            "ORDER BY l.id ASC LIMIT 1")
    AttendanceLocationPO findByUserId(@Param("userId") Long userId);
}