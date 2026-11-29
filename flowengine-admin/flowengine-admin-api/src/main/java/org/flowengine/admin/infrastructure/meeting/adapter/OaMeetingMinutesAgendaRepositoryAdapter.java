package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesAgendaEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingMinutesAgendaRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMinutesAgendaMapper;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 会议纪要议程仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingMinutesAgendaRepositoryAdapter implements OaMeetingMinutesAgendaRepository {

    private final OaMeetingMinutesAgendaMapper oaMeetingMinutesAgendaMapper;

    @Override
    public Optional<OaMeetingMinutesAgendaEntity> findById(String id) {
        OaMeetingMinutesAgendaEntity entity = oaMeetingMinutesAgendaMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingMinutesAgendaEntity> findByMinutesId(String minutesId) {
        LambdaQueryWrapper<OaMeetingMinutesAgendaEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingMinutesAgendaEntity::getMinutesId, minutesId)
               .orderByAsc(OaMeetingMinutesAgendaEntity::getId);
        return oaMeetingMinutesAgendaMapper.selectList(wrapper);
    }

    @Override
    public List<OaMeetingMinutesAgendaEntity> findByMinutesIds(Collection<String> minutesIds) {
        if (minutesIds == null || minutesIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<OaMeetingMinutesAgendaEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(OaMeetingMinutesAgendaEntity::getMinutesId, minutesIds)
               .orderByAsc(OaMeetingMinutesAgendaEntity::getMinutesId)
               .orderByAsc(OaMeetingMinutesAgendaEntity::getId);
        return oaMeetingMinutesAgendaMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingMinutesAgendaEntity entity) {
        oaMeetingMinutesAgendaMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingMinutesAgendaEntity entity) {
        return oaMeetingMinutesAgendaMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingMinutesAgendaMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMinutesId(String minutesId) {
        return oaMeetingMinutesAgendaMapper.deleteByMinutesId(minutesId) > 0;
    }
}
