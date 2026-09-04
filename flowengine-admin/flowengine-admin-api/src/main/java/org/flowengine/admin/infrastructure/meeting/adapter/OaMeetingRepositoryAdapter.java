package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.meeting.dto.MeetingQueryDTO;
import org.flowengine.admin.application.meeting.vo.MeetingStatisticsVO;
import org.flowengine.admin.application.meeting.vo.MeetingVO;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingRepositoryAdapter implements OaMeetingRepository {

    private final OaMeetingMapper oaMeetingMapper;

    @Override
    public Optional<OaMeetingEntity> findById(String id) {
        OaMeetingEntity entity = oaMeetingMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingEntity> findByRoomId(String roomId) {
        LambdaQueryWrapper<OaMeetingEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingEntity::getRoomId, roomId)
               .eq(OaMeetingEntity::getDelFlag, "0")
               .orderByDesc(OaMeetingEntity::getBeginDate);
        return oaMeetingMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingEntity entity) {
        oaMeetingMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingEntity entity) {
        return oaMeetingMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<MeetingVO> selectMeetingPage(Page<MeetingVO> page, MeetingQueryDTO dto) {
        return oaMeetingMapper.selectMeetingPage(page, dto);
    }

    @Override
    public List<MeetingStatisticsVO.StatusCount> selectMeetingStatistics() {
        return oaMeetingMapper.selectMeetingStatistics();
    }
}
