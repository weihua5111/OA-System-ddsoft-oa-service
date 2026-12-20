package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.Reservation;
import org.flowengine.meeting.domain.model.meeting.query.ReservationQuery;
import org.flowengine.meeting.domain.model.meeting.repository.ReservationRepository;
import org.flowengine.meeting.infrastructure.mapper.ReservationMapper;
import org.flowengine.meeting.infrastructure.persistence.ReservationPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * 预定仓储实现。冲突检测走 Mapper 注解 SQL（半开区间），其余 LambdaQueryWrapper。
 */
@Repository
@RequiredArgsConstructor
public class ReservationRepositoryImpl implements ReservationRepository {

    private final ReservationMapper mapper;

    @Override
    public Reservation save(Reservation reservation) {
        ReservationPO po = toPO(reservation);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        reservation.setId(po.getId());
        return reservation;
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<Reservation> findConflicts(Long roomId, LocalDate date, LocalTime start, LocalTime end, Long excludeId) {
        return mapper.findConflicts(roomId, date, start, end, excludeId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findByRoomAndDateRange(Long roomId, LocalDate from, LocalDate to) {
        return mapper.selectList(new LambdaQueryWrapper<ReservationPO>()
                .eq(ReservationPO::getRoomId, roomId)
                .eq(ReservationPO::getDelFlag, "0")
                .between(ReservationPO::getUseDate, from, to)
                .notIn(ReservationPO::getStatus, List.of("cancelled", "released"))
                .orderByAsc(ReservationPO::getUseDate, ReservationPO::getStartTime))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<Reservation> findActiveByMeetingId(Long meetingId) {
        return mapper.findActiveByMeetingId(meetingId).stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<Reservation> selectPage(int pageNum, int pageSize, ReservationQuery query) {
        LambdaQueryWrapper<ReservationPO> w = new LambdaQueryWrapper<ReservationPO>()
                .eq(ReservationPO::getDelFlag, "0");
        if (query.ownerId() != null) {
            w.eq(ReservationPO::getOwnerId, query.ownerId());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(ReservationPO::getStatus, query.status());
        }
        w.orderByDesc(ReservationPO::getUseDate, ReservationPO::getStartTime);
        IPage<ReservationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(page.getRecords().stream().map(this::toDomain).toList(),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Optional<Reservation> findByRequestId(String requestId) {
        return Optional.ofNullable(mapper.findByRequestId(requestId)).map(this::toDomain);
    }

    @Override
    public List<Reservation> findAllForStatistics() {
        return mapper.selectList(new LambdaQueryWrapper<ReservationPO>()
                        .eq(ReservationPO::getDelFlag, "0")
                        .notIn(ReservationPO::getStatus, List.of("cancelled", "released")))
                .stream().map(this::toDomain).toList();
    }

    private Reservation toDomain(ReservationPO po) {
        Reservation r = new Reservation();
        r.setId(po.getId());
        r.setRoomId(po.getRoomId());
        r.setUseDate(po.getUseDate());
        r.setStartTime(po.getStartTime());
        r.setEndTime(po.getEndTime());
        r.setTitle(po.getTitle());
        r.setOwner(po.getOwner());
        r.setOwnerId(po.getOwnerId());
        r.setDept(po.getDept());
        r.setServices(po.getServices() == null ? List.of() : JsonUtils.parseArray(po.getServices(), String.class));
        r.setSource(po.getSource());
        r.setMeetingId(po.getMeetingId());
        r.setStatus(po.getStatus());
        r.setRequestId(po.getRequestId());
        r.setTenantId(po.getTenantId());
        r.setDelFlag(po.getDelFlag());
        r.setCreateBy(po.getCreateBy());
        r.setCreateTime(po.getCreateTime());
        r.setUpdateBy(po.getUpdateBy());
        r.setUpdateTime(po.getUpdateTime());
        return r;
    }

    private ReservationPO toPO(Reservation r) {
        ReservationPO po = new ReservationPO();
        po.setId(r.getId());
        po.setRoomId(r.getRoomId());
        po.setUseDate(r.getUseDate());
        po.setStartTime(r.getStartTime());
        po.setEndTime(r.getEndTime());
        po.setTitle(r.getTitle());
        po.setOwner(r.getOwner());
        po.setOwnerId(r.getOwnerId());
        po.setDept(r.getDept());
        po.setServices(JsonUtils.toJsonString(r.getServices()));
        po.setSource(r.getSource());
        po.setMeetingId(r.getMeetingId());
        po.setStatus(r.getStatus());
        po.setRequestId(r.getRequestId());
        po.setDelFlag(r.getDelFlag() == null ? "0" : r.getDelFlag());
        return po;
    }
}
