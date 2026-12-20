package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingRoom;
import org.flowengine.meeting.domain.model.meeting.query.RoomQuery;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRoomRepository;
import org.flowengine.meeting.domain.model.meeting.valueobject.RoomImage;
import org.flowengine.meeting.infrastructure.mapper.MeetingRoomMapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingRoomPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 会议室仓储实现。JSONB 列在此序列化，领域层不感知存储格式。
 */
@Repository
@RequiredArgsConstructor
public class MeetingRoomRepositoryImpl implements MeetingRoomRepository {

    private final MeetingRoomMapper mapper;

    @Override
    public MeetingRoom save(MeetingRoom room) {
        MeetingRoomPO po = toPO(room);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        room.setId(po.getId());
        return room;
    }

    @Override
    public Optional<MeetingRoom> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<MeetingRoom> findAllEnabled() {
        List<MeetingRoomPO> pos = mapper.selectList(new LambdaQueryWrapper<MeetingRoomPO>()
                .eq(MeetingRoomPO::getStatus, MeetingRoom.ENABLED)
                .eq(MeetingRoomPO::getDelFlag, "0")
                .orderByAsc(MeetingRoomPO::getSort));
        return pos.stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<MeetingRoom> selectPage(int pageNum, int pageSize, RoomQuery query) {
        LambdaQueryWrapper<MeetingRoomPO> w = new LambdaQueryWrapper<MeetingRoomPO>()
                .eq(MeetingRoomPO::getDelFlag, "0");
        if (query.building() != null && !query.building().isBlank()) {
            w.eq(MeetingRoomPO::getBuilding, query.building());
        }
        if (query.floor() != null && !query.floor().isBlank()) {
            w.eq(MeetingRoomPO::getFloor, query.floor());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(MeetingRoomPO::getStatus, query.status());
        }
        if (query.capacityMin() != null) {
            w.ge(MeetingRoomPO::getCapacity, query.capacityMin());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(MeetingRoomPO::getName, query.keyword());
        }
        w.orderByAsc(MeetingRoomPO::getSort);
        IPage<MeetingRoomPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        List<MeetingRoom> rows = page.getRecords().stream().map(this::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public void logicalDeleteById(Long id) {
        MeetingRoomPO po = new MeetingRoomPO();
        po.setId(id);
        po.setDelFlag("1");
        mapper.updateById(po);
    }

    @Override
    public void lockById(Long id) {
        // 锁不到行说明会议室不存在或已删，交给上层 findById 抛出更明确的业务异常。
        mapper.lockById(id);
    }

    @Override
    public List<MeetingRoom> findAllForStatistics() {
        return mapper.selectList(new LambdaQueryWrapper<MeetingRoomPO>().eq(MeetingRoomPO::getDelFlag, "0"))
                .stream().map(this::toDomain).toList();
    }

    private MeetingRoom toDomain(MeetingRoomPO po) {
        MeetingRoom room = new MeetingRoom();
        room.setId(po.getId());
        room.setName(po.getName());
        room.setBuilding(po.getBuilding());
        room.setFloor(po.getFloor());
        room.setCapacity(po.getCapacity());
        room.setDevices(parseList(po.getDevices(), String.class));
        room.setServices(parseList(po.getServices(), String.class));
        List<RoomImage> images = po.getImages() == null ? List.of()
                : JsonUtils.parseArray(po.getImages(), RoomImage.class);
        room.setImages(images);
        room.setPhotos(images.size());
        room.setOpenDays(parseList(po.getOpenDays(), Integer.class));
        room.setOpenBegin(po.getOpenBegin());
        room.setOpenEnd(po.getOpenEnd());
        room.setStatus(po.getStatus());
        room.setSort(po.getSort());
        room.setRemark(po.getRemark());
        room.setTenantId(po.getTenantId());
        room.setDelFlag(po.getDelFlag());
        room.setCreateBy(po.getCreateBy());
        room.setCreateTime(po.getCreateTime());
        room.setUpdateBy(po.getUpdateBy());
        room.setUpdateTime(po.getUpdateTime());
        return room;
    }

    private MeetingRoomPO toPO(MeetingRoom room) {
        MeetingRoomPO po = new MeetingRoomPO();
        po.setId(room.getId());
        po.setName(room.getName());
        po.setBuilding(room.getBuilding());
        po.setFloor(room.getFloor());
        po.setCapacity(room.getCapacity());
        po.setDevices(JsonUtils.toJsonString(room.getDevices()));
        po.setServices(JsonUtils.toJsonString(room.getServices()));
        po.setImages(JsonUtils.toJsonString(room.getImages()));
        po.setPhotos(room.getImages() == null ? 0 : room.getImages().size());
        po.setOpenDays(JsonUtils.toJsonString(room.getOpenDays()));
        po.setOpenBegin(room.getOpenBegin());
        po.setOpenEnd(room.getOpenEnd());
        po.setStatus(room.getStatus());
        po.setSort(room.getSort());
        po.setRemark(room.getRemark());
        po.setDelFlag(room.getDelFlag() == null ? "0" : room.getDelFlag());
        return po;
    }

    private static <T> List<T> parseList(String json, Class<T> type) {
        return json == null ? List.of() : JsonUtils.parseArray(json, type);
    }
}
