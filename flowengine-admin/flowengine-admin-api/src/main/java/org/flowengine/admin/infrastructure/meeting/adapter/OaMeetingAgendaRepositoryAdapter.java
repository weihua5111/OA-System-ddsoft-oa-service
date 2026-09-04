package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingAgendaEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingAgendaRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingAgendaMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议议程仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingAgendaRepositoryAdapter implements OaMeetingAgendaRepository {

    private final OaMeetingAgendaMapper oaMeetingAgendaMapper;

    @Override
    public Optional<OaMeetingAgendaEntity> findById(String id) {
        OaMeetingAgendaEntity entity = oaMeetingAgendaMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingAgendaEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingAgendaEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingAgendaEntity::getMeetingId, meetingId)
               .orderByAsc(OaMeetingAgendaEntity::getSort);
        return oaMeetingAgendaMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingAgendaEntity entity) {
        oaMeetingAgendaMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingAgendaEntity entity) {
        return oaMeetingAgendaMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingAgendaMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMeetingId(String meetingId) {
        return oaMeetingAgendaMapper.deleteByMeetingId(meetingId) > 0;
    }
}
