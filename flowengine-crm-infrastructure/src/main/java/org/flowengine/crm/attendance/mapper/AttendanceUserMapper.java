package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceUserPO;

import java.util.List;

/**
 * 考勤用户 Mapper
 */
@Mapper
public interface AttendanceUserMapper extends BaseMapper<AttendanceUserPO> {

    /**
     * 根据用户ID查询
     */
    @Select("SELECT * FROM attendance_user WHERE del_flag = '0' AND user_id = #{userId} LIMIT 1")
    AttendanceUserPO findByUserId(@Param("userId") Long userId);

    /**
     * 根据用户类型查询
     */
    @Select("SELECT * FROM attendance_user WHERE del_flag = '0' AND user_type = #{userType}")
    List<AttendanceUserPO> findByUserType(@Param("userType") String userType);

    /**
     * 根据考勤地点ID查询用户（修复仓储层恒返回空列表的「简化实现」）
     */
    @Select("SELECT * FROM attendance_user WHERE del_flag = '0' AND location_id = #{locationId}")
    List<AttendanceUserPO> findByLocationId(@Param("locationId") Long locationId);

    /**
     * 检查用户是否存在
     */
    @Select("SELECT COUNT(1) > 0 FROM attendance_user WHERE del_flag = '0' AND user_id = #{userId}")
    boolean existsByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否已关联考勤地点
     */
    @Select("SELECT COUNT(1) > 0 FROM attendance_user WHERE del_flag = '0' " +
            "AND user_id = #{userId} AND location_id = #{locationId}")
    boolean existsByUserIdAndLocationId(@Param("userId") Long userId, @Param("locationId") Long locationId);
}