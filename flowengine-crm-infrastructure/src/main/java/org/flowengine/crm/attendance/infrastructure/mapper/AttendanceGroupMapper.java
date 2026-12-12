package org.flowengine.crm.attendance.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupPO;

import java.util.List;

/**
 * 考勤组 Mapper
 */
@Mapper
public interface AttendanceGroupMapper extends BaseMapper<AttendanceGroupPO> {

    /**
     * 查询用户所属的启用考勤组：组-用户关系落在 attendance_group_user（uuid 关联组，user_id 关联用户），
     * 修复原先忽略 userId 返回全部启用组的「简化实现」。ORDER BY g.id ASC 保证取数顺序确定。
     */
    @Select("SELECT g.* FROM attendance_group g " +
            "JOIN attendance_group_user gu ON gu.uuid = g.uuid AND gu.del_flag = '0' " +
            "WHERE g.del_flag = '0' AND g.enable = '1' AND gu.user_id = #{userId} " +
            "ORDER BY g.id ASC")
    List<AttendanceGroupPO> findByUserId(@Param("userId") Long userId);

    /**
     * 根据时间段查询考勤组：组时间段须完整覆盖查询区间 [startTime, endTime]。
     * 修复原先只拿 startTime 当 currentTime、endTime 被忽略的缺陷；
     * 调用方传点查询（startTime == endTime）时语义等价于「该时刻在组时间段内」。
     * ORDER BY id ASC 保证多组命中时 LIMIT 1 取数确定。
     */
    @Select("SELECT * FROM attendance_group WHERE del_flag = '0' " +
            "AND enable = '1' " +
            "AND start_time <= #{startTime} " +
            "AND end_time >= #{endTime} " +
            "ORDER BY id ASC LIMIT 1")
    AttendanceGroupPO findByTimeRange(@Param("startTime") String startTime,
                                      @Param("endTime") String endTime);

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