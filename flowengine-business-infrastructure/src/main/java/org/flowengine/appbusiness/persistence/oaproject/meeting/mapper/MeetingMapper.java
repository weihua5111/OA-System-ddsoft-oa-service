package org.flowengine.appbusiness.persistence.oaproject.meeting.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.appbusiness.persistence.oaproject.meeting.po.MeetingPO;
import org.flowengine.appbusiness.persistence.oaproject.meeting.dto.MeetingQueryDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议 Mapper（骨架）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MeetingMapper extends BaseMapper<MeetingPO> {

    /**
     * 分页查询会议列表
     */
    @Select("<script>"
        + "SELECT * FROM oa_meeting WHERE del_flag = '0'"
        + "<if test='dto.keyword != null and dto.keyword != &quot;&quot;'>"
        + " AND (meeting_title LIKE CONCAT('%', #{dto.keyword}, '%')"
        + " OR location LIKE CONCAT('%', #{dto.keyword}, '%'))"
        + "</if>"
        + "<if test='dto.status != null'> AND status = #{dto.status}</if>"
        + "<if test='dto.meetingType != null'> AND meeting_type = #{dto.meetingType}</if>"
        + "<if test='dto.hostUserId != null'> AND host_user_id = #{dto.hostUserId}</if>"
        + "<if test='dto.meetingRoomId != null'> AND meeting_room_id = #{dto.meetingRoomId}</if>"
        + "<if test='dto.startTimeFrom != null'> AND start_time &gt;= #{dto.startTimeFrom}</if>"
        + "<if test='dto.startTimeTo != null'> AND start_time &lt;= #{dto.startTimeTo}</if>"
        + "<if test='dto.endTimeFrom != null'> AND end_time &gt;= #{dto.endTimeFrom}</if>"
        + "<if test='dto.endTimeTo != null'> AND end_time &lt;= #{dto.endTimeTo}</if>"
        + "<if test='dto.createBy != null'> AND create_by = #{dto.createBy}</if>"
        + "<if test='dto.tenantId != null'> AND tenant_id = #{dto.tenantId}</if>"
        + " ORDER BY create_time DESC"
        + "</script>")
    IPage<MeetingPO> selectMeetingPage(Page<MeetingPO> page, @Param("dto") MeetingQueryDTO dto);

    /**
     * 根据ID查询会议
     */
    @Select("SELECT * FROM oa_meeting WHERE id = #{id} AND del_flag = '0'")
    MeetingPO selectMeetingById(@Param("id") Long id);

    /**
     * 根据会议流水号查询
     */
    @Select("SELECT * FROM oa_meeting WHERE meeting_no = #{meetingNo} AND del_flag = '0'")
    MeetingPO selectMeetingByNo(@Param("meetingNo") String meetingNo);

    /**
     * 统计会议数量
     */
    @Select("<script>"
        + "SELECT COUNT(*) FROM oa_meeting WHERE del_flag = '0'"
        + "<if test='dto.keyword != null and dto.keyword != &quot;&quot;'>"
        + " AND (meeting_title LIKE CONCAT('%', #{dto.keyword}, '%')"
        + " OR location LIKE CONCAT('%', #{dto.keyword}, '%'))"
        + "</if>"
        + "<if test='dto.status != null'> AND status = #{dto.status}</if>"
        + "<if test='dto.meetingType != null'> AND meeting_type = #{dto.meetingType}</if>"
        + "</script>")
    Long countMeetings(@Param("dto") MeetingQueryDTO dto);

    /**
     * 根据状态统计数量
     */
    @Select("SELECT COUNT(*) FROM oa_meeting WHERE status = #{status} AND del_flag = '0'")
    Long countByStatus(@Param("status") Integer status);

    /**
     * 更新会议状态
     */
    @Update("UPDATE oa_meeting SET status = #{status}, update_time = NOW() WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 更新会议为已取消
     */
    @Update("UPDATE oa_meeting SET status = 4, cancel_reason = #{reason}, update_time = NOW() WHERE id = #{id}")
    int cancelMeeting(@Param("id") Long id, @Param("reason") String reason);

    /**
     * 查询某会议室在某时间段的会议
     */
    @Select("<script>"
        + "SELECT * FROM oa_meeting WHERE del_flag = '0'"
        + " AND status IN (1, 2)"
        + " AND meeting_room_id = #{roomId}"
        + " AND ((start_time &lt;= #{startTime} AND end_time &gt;= #{startTime})"
        + " OR (start_time &lt;= #{endTime} AND end_time &gt;= #{endTime})"
        + " OR (start_time &gt;= #{startTime} AND end_time &lt;= #{endTime}))"
        + "</script>")
    List<MeetingPO> selectConflictMeetings(@Param("roomId") Long roomId,
                                          @Param("startTime") LocalDateTime startTime,
                                          @Param("endTime") LocalDateTime endTime);

    /**
     * 批量更新会议状态
     */
    @Update("<script>"
        + "UPDATE oa_meeting SET status = #{status}, update_time = NOW()"
        + " WHERE id IN"
        + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>"
        + "#{id}"
        + "</foreach>"
        + "</script>")
    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") Integer status);
}
