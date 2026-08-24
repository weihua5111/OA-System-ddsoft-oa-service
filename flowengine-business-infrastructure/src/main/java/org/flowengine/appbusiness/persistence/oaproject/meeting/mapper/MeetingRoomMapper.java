package org.flowengine.appbusiness.persistence.oaproject.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.appbusiness.persistence.oaproject.meeting.po.MeetingRoomPO;

import java.util.List;

/**
 * 会议室 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MeetingRoomMapper extends BaseMapper<MeetingRoomPO> {

    /**
     * 查询所有可用会议室（状态=1 且未删除）
     */
    @Select("SELECT * FROM fe_oa_meeting_room WHERE del_flag = '0' AND status = 1 ORDER BY id")
    List<MeetingRoomPO> selectAvailableRooms();

    /**
     * 根据ID查询会议室
     */
    @Select("SELECT * FROM fe_oa_meeting_room WHERE id = #{id} AND del_flag = '0'")
    MeetingRoomPO selectById(@Param("id") Long id);

    /**
     * 根据IDs查询会议室列表
     */
    @Select("<script>"
        + "SELECT * FROM fe_oa_meeting_room WHERE del_flag = '0' AND id IN"
        + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>"
        + "#{id}"
        + "</foreach>"
        + "</script>")
    List<MeetingRoomPO> selectByIds(@Param("ids") List<Long> ids);

    /**
     * 查询已被预约的会议室ID列表（指定时间段内仍有待开启的会议）
     */
    @Select("<script>"
        + "SELECT DISTINCT meeting_room_id FROM oa_meeting"
        + " WHERE del_flag = '0' AND status IN (1, 2)"
        + " AND meeting_room_id IS NOT NULL"
        + " AND ((start_time &lt;= #{startTime} AND end_time &gt;= #{startTime})"
        + " OR (start_time &lt;= #{endTime} AND end_time &gt;= #{endTime})"
        + " OR (start_time &gt;= #{startTime} AND end_time &lt;= #{endTime}))"
        + "</script>")
    List<Long> selectOccupiedRoomIds(@Param("startTime") java.time.LocalDateTime startTime,
                                     @Param("endTime") java.time.LocalDateTime endTime);
}
