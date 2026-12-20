package org.flowengine.meeting.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.meeting.infrastructure.persistence.ReservationPO;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 预定 Mapper。冲突检测用显式列 + 半开区间，与领域策略同口径。
 */
@Mapper
public interface ReservationMapper extends BaseMapper<ReservationPO> {

    @Select("SELECT id, room_id, use_date, start_time, end_time, title, owner, owner_id, dept, services, " +
            "source, meeting_id, status, request_id, tenant_id, del_flag, create_by, create_time, update_by, update_time " +
            "FROM mt_reservation WHERE del_flag = '0' AND room_id = #{roomId} AND use_date = #{date} " +
            "AND status IN ('confirmed','checked_in') AND start_time < #{end} AND end_time > #{start} " +
            "AND (#{excludeId} IS NULL OR id <> #{excludeId})")
    List<ReservationPO> findConflicts(@Param("roomId") Long roomId, @Param("date") LocalDate date,
                                      @Param("start") LocalTime start, @Param("end") LocalTime end,
                                      @Param("excludeId") Long excludeId);

    @Select("SELECT id, room_id, use_date, start_time, end_time, title, owner, owner_id, dept, services, " +
            "source, meeting_id, status, request_id, tenant_id, del_flag, create_by, create_time, update_by, update_time " +
            "FROM mt_reservation WHERE del_flag = '0' AND meeting_id = #{meetingId} " +
            "AND status NOT IN ('cancelled','released') ORDER BY start_time")
    List<ReservationPO> findActiveByMeetingId(@Param("meetingId") Long meetingId);

    @Select("SELECT id, room_id, use_date, start_time, end_time, title, owner, owner_id, dept, services, " +
            "source, meeting_id, status, request_id, tenant_id, del_flag, create_by, create_time, update_by, update_time " +
            "FROM mt_reservation WHERE del_flag = '0' AND request_id = #{requestId} LIMIT 1")
    ReservationPO findByRequestId(@Param("requestId") String requestId);
}
