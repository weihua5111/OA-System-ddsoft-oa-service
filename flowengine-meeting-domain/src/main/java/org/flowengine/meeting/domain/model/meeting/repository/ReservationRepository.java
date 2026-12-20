package org.flowengine.meeting.domain.model.meeting.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.Reservation;
import org.flowengine.meeting.domain.model.meeting.query.ReservationQuery;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository {

    Reservation save(Reservation reservation);

    Optional<Reservation> findById(Long id);

    /** 冲突复查：同房间同日、状态有效、半开区间重叠、排除自身。 */
    List<Reservation> findConflicts(Long roomId, LocalDate date, LocalTime start, LocalTime end, Long excludeId);

    List<Reservation> findByRoomAndDateRange(Long roomId, LocalDate from, LocalDate to);

    List<Reservation> findActiveByMeetingId(Long meetingId);

    PageResult<Reservation> selectPage(int pageNum, int pageSize, ReservationQuery query);

    Optional<Reservation> findByRequestId(String requestId);

    /** 统计聚合一次取回全部有效预定，内存过滤，禁逐状态 count。 */
    List<Reservation> findAllForStatistics();
}
