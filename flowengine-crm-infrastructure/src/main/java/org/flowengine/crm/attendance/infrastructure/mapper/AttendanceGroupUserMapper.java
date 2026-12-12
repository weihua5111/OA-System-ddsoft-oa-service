package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupUserPO;

import java.util.List;

/**
 * 考勤组用户关联 Mapper
 */
@Mapper
public interface AttendanceGroupUserMapper extends BaseMapper<AttendanceGroupUserPO> {

    /**
     * 根据UUID查询用户列表
     */
    @Select("SELECT * FROM attendance_group_user WHERE del_flag = '0' AND uuid = #{uuid}")
    List<AttendanceGroupUserPO> findByUuid(@Param("uuid") String uuid);

    /**
     * 根据用户ID查询关联记录（修复仓储层恒返回空列表的「简化实现」）
     */
    @Select("SELECT * FROM attendance_group_user WHERE del_flag = '0' AND user_id = #{userId}")
    List<AttendanceGroupUserPO> findByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否已关联
     */
    @Select("SELECT COUNT(1) > 0 FROM attendance_group_user WHERE del_flag = '0' AND user_id = #{userId}")
    boolean existsByUserId(@Param("userId") Long userId);
}