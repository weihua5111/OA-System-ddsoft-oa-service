package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.application.dto.RoomImageDTO;
import org.flowengine.meeting.application.dto.RoomImageRemoveDTO;
import org.flowengine.meeting.application.dto.RoomSaveDTO;
import org.flowengine.meeting.application.dto.RoomStatusDTO;
import org.flowengine.meeting.application.vo.ReservationVO;
import org.flowengine.meeting.application.vo.RoomVO;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingRoom;
import org.flowengine.meeting.domain.model.meeting.entity.Reservation;
import org.flowengine.meeting.domain.model.meeting.query.RoomQuery;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRoomRepository;
import org.flowengine.meeting.domain.model.meeting.repository.ReservationRepository;
import org.flowengine.meeting.domain.model.meeting.valueobject.RoomImage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 会议室应用服务。只注入领域仓储端口与转换器，事务仅在 public 方法边界。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class RoomAppService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MeetingRoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final MeetingAssembler assembler;

    public PageResult<RoomVO> list(int pageNum, int pageSize, RoomQuery query) {
        int size = Math.min(pageSize, MAX_PAGE_SIZE);
        return mapPage(roomRepository.selectPage(pageNum, size, query));
    }

    public RoomVO detail(Long id) {
        return assembler.room(findRoom(id));
    }

    public RoomVO save(RoomSaveDTO dto) {
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ServiceException("会议室名称不能为空");
        }
        if (dto.capacity() == null || dto.capacity() <= 0) {
            throw new ServiceException("容纳人数必须大于 0");
        }
        validateOpenDays(dto.openDays());

        MeetingRoom room = dto.id() == null ? new MeetingRoom() : findRoom(dto.id());
        room.setName(dto.name());
        room.setBuilding(dto.building());
        room.setFloor(dto.floor());
        room.setCapacity(dto.capacity());
        room.setDevices(dto.devices() == null ? List.of() : dto.devices());
        room.setServices(dto.services() == null ? List.of() : dto.services());
        room.setImages(MeetingCodec.images(dto.images()));
        room.setOpenDays(dto.openDays() == null ? List.of() : dto.openDays());
        room.setOpenBegin(dto.openBegin());
        room.setOpenEnd(dto.openEnd());
        room.setStatus(dto.status() == null ? MeetingRoom.ENABLED : dto.status());
        room.setSort(dto.sort() == null ? 0 : dto.sort());
        room.setRemark(dto.remark());
        return assembler.room(roomRepository.save(room));
    }

    /** 软删会议室，历史占用记录保留，不级联删除——前端"删除会议室保留占用"口径。 */
    public void remove(Long id) {
        findRoom(id);
        roomRepository.logicalDeleteById(id);
    }

    public RoomVO changeStatus(Long id, RoomStatusDTO dto) {
        MeetingRoom room = findRoom(id);
        if (dto.status() == null || dto.status().isBlank()) {
            throw new ServiceException("状态不能为空");
        }
        room.setStatus(dto.status());
        return assembler.room(roomRepository.save(room));
    }

    /** 新增图库条目置顶，photos 由 images 长度实时派生，避免冗余计数漂移。 */
    public RoomVO addImage(RoomImageDTO dto) {
        MeetingRoom room = findRoom(dto.roomId());
        RoomImage image = new RoomImage(UUID.randomUUID().toString(), dto.name(), dto.url(), dto.kind());
        List<RoomImage> images = new ArrayList<>(room.getImages());
        images.add(0, image);
        room.setImages(images);
        return assembler.room(roomRepository.save(room));
    }

    public RoomVO removeImage(RoomImageRemoveDTO dto) {
        MeetingRoom room = findRoom(dto.roomId());
        List<RoomImage> images = new ArrayList<>(room.getImages());
        images.removeIf(img -> dto.imageId() != null && dto.imageId().equals(img.getId()));
        room.setImages(images);
        return assembler.room(roomRepository.save(room));
    }

    /** 会议室占用日历：返回区间内有效占用，排除已取消/已释放。 */
    public List<ReservationVO> calendar(Long roomId, LocalDate start, LocalDate end) {
        findRoom(roomId);
        return reservationRepository.findByRoomAndDateRange(roomId, start, end).stream()
                .filter(r -> !isTerminated(r.getStatus()))
                .map(assembler::reservation)
                .toList();
    }

    private MeetingRoom findRoom(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议室不存在或已被删除"));
    }

    private void validateOpenDays(List<Integer> openDays) {
        if (openDays == null) {
            return;
        }
        for (Integer day : openDays) {
            if (day == null || day < 0 || day > 6) {
                throw new ServiceException("开放日取值范围为 0（周日）至 6（周六）");
            }
        }
    }

    private boolean isTerminated(String status) {
        return "cancelled".equals(status) || "released".equals(status);
    }

    private PageResult<RoomVO> mapPage(PageResult<MeetingRoom> page) {
        return PageResult.of(page.getRows().stream().map(assembler::room).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }
}
