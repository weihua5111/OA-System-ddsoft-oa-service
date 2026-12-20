package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.ReservationCheckDTO;
import org.flowengine.meeting.application.dto.ReservationSaveDTO;
import org.flowengine.meeting.application.vo.CheckVO;
import org.flowengine.meeting.application.vo.ReservationVO;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingRoom;
import org.flowengine.meeting.domain.model.meeting.entity.Reservation;
import org.flowengine.meeting.domain.model.meeting.query.ReservationQuery;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRoomRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ReservationRepository;
import org.flowengine.meeting.domain.service.OpenPolicy;
import org.flowengine.meeting.domain.service.ReservationStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 会议室预定应用服务。冲突检测是本模块并发核心，所有写入口共用会议室行锁串行化。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ReservationAppService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MeetingRoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final MeetingAssembler assembler;

    /** 只读冲突预检：与前端 findConflicts 等价，开放日文案不在此处抛错。 */
    public CheckVO check(ReservationCheckDTO dto) {
        LocalDate date = MeetingCodec.date(dto.date());
        LocalTime start = MeetingCodec.time(dto.start());
        LocalTime end = MeetingCodec.time(dto.end());
        List<Reservation> conflicts = reservationRepository.findConflicts(
                dto.roomId(), date, start, end, dto.excludeId());
        CheckVO vo = new CheckVO();
        vo.setAvailable(conflicts.isEmpty());
        vo.setConflicts(conflicts.stream().map(assembler::reservation).toList());
        return vo;
    }

    /**
     * 预定保存：参数解析 → 行锁 → 锁内幂等复查 → 开放校验 → 锁内冲突复查 → 写库。
     * 行锁覆盖"复查+写入"全程：并发同会议室请求串行化，并发同 requestId 请求在锁内被幂等挡回，
     * DB 唯一索引再兜底极端跨会议室重放，三层共同避免重复写入。
     */
    public ReservationVO save(ReservationSaveDTO dto) {
        LocalDate date = MeetingCodec.date(dto.date());
        LocalTime start = MeetingCodec.time(dto.start());
        LocalTime end = MeetingCodec.time(dto.end());
        if (date == null || start == null || end == null) {
            throw new ServiceException("预定日期与时段不能为空");
        }

        // 先锁会议室行，锁内再做幂等与冲突复查；无锁时两个并发事务会同时通过复查。
        roomRepository.lockById(dto.roomId());
        if (dto.requestId() != null && !dto.requestId().isBlank()) {
            var existing = reservationRepository.findByRequestId(dto.requestId());
            if (existing.isPresent()) {
                return assembler.reservation(existing.get());
            }
        }
        MeetingRoom room = roomRepository.findById(dto.roomId())
                .orElseThrow(() -> new ServiceException("会议室不存在或已被删除"));
        OpenPolicy.check(room, date, start, end, LocalDateTime.now());

        List<Reservation> conflicts = reservationRepository.findConflicts(
                dto.roomId(), date, start, end, dto.id());
        if (!conflicts.isEmpty()) {
            Reservation first = conflicts.get(0);
            throw new ServiceException("时段冲突：" + first.getTitle()
                    + "（" + first.getStartTime() + "-" + first.getEndTime() + "）");
        }

        Reservation reservation = dto.id() == null ? new Reservation() : findReservation(dto.id());
        reservation.setRoomId(dto.roomId());
        reservation.setUseDate(date);
        reservation.setStartTime(start);
        reservation.setEndTime(end);
        reservation.setTitle(dto.title());
        reservation.setOwner(dto.owner());
        reservation.setOwnerId(dto.ownerId());
        reservation.setDept(dto.dept());
        reservation.setServices(dto.services() == null ? List.of() : dto.services());
        reservation.setSource(dto.source() == null ? "manual" : dto.source());
        reservation.setMeetingId(dto.meetingId());
        reservation.setRequestId(dto.requestId());
        if (reservation.getStatus() == null) {
            reservation.setStatus(ReservationStateMachine.CONFIRMED);
        }
        return assembler.reservation(reservationRepository.save(reservation));
    }

    public void cancel(Long id) {
        Reservation reservation = findReservation(id);
        ReservationStateMachine.requireCancel(reservation.getStatus());
        reservation.setStatus(ReservationStateMachine.CANCELLED);
        reservationRepository.save(reservation);
    }

    public PageResult<ReservationVO> my(int pageNum, int pageSize, String status) {
        int size = Math.min(pageSize, MAX_PAGE_SIZE);
        ReservationQuery query = new ReservationQuery(status, SecurityUtils.getUserId());
        return mapPage(reservationRepository.selectPage(pageNum, size, query));
    }

    public ReservationVO ofMeeting(Long meetingId) {
        return reservationRepository.findActiveByMeetingId(meetingId).stream()
                .findFirst()
                .map(assembler::reservation)
                .orElse(null);
    }

    private Reservation findReservation(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ServiceException("预定不存在或已被删除"));
    }

    private PageResult<ReservationVO> mapPage(PageResult<Reservation> page) {
        return PageResult.of(page.getRows().stream().map(assembler::reservation).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }
}
