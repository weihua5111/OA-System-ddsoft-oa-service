package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.meeting.dto.MeetingRoomQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingRoomVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingRoomEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingRoomRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingRoomMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议室仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingRoomRepositoryAdapter implements OaMeetingRoomRepository {

    private final OaMeetingRoomMapper oaMeetingRoomMapper;

    @Override
    public Optional<OaMeetingRoomEntity> findById(String id) {
        OaMeetingRoomEntity entity = oaMeetingRoomMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingRoomEntity> findAllEnabled() {
        LambdaQueryWrapper<OaMeetingRoomEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingRoomEntity::getStatus, OaMeetingRoomEntity.STATUS_ENABLED)
               .eq(OaMeetingRoomEntity::getDelFlag, "0")
               .orderByAsc(OaMeetingRoomEntity::getSortNum)
               .orderByAsc(OaMeetingRoomEntity::getCreateTime);
        return oaMeetingRoomMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingRoomEntity entity) {
        oaMeetingRoomMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingRoomEntity entity) {
        return oaMeetingRoomMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingRoomMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<MeetingRoomVO> selectMeetingRoomPage(Page<MeetingRoomVO> page, MeetingRoomQueryDTO dto) {
        return oaMeetingRoomMapper.selectMeetingRoomPage(page, dto);
    }
}
