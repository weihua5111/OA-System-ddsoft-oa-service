package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingMinutesEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingMinutesRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingMinutesMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议纪要仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingMinutesRepositoryAdapter implements OaMeetingMinutesRepository {

    private final OaMeetingMinutesMapper oaMeetingMinutesMapper;

    @Override
    public Optional<OaMeetingMinutesEntity> findById(String id) {
        OaMeetingMinutesEntity entity = oaMeetingMinutesMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingMinutesEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingMinutesEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingMinutesEntity::getMeetingId, meetingId)
               .eq(OaMeetingMinutesEntity::getDelFlag, "0")
               .orderByDesc(OaMeetingMinutesEntity::getCreateTime);
        return oaMeetingMinutesMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingMinutesEntity entity) {
        oaMeetingMinutesMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingMinutesEntity entity) {
        return oaMeetingMinutesMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingMinutesMapper.deleteById(id) > 0;
    }
}
