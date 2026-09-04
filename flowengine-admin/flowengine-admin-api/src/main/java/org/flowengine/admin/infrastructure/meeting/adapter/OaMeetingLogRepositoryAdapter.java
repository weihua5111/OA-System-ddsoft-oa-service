package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingLogEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingLogRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingLogMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议日志仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingLogRepositoryAdapter implements OaMeetingLogRepository {

    private final OaMeetingLogMapper oaMeetingLogMapper;

    @Override
    public Optional<OaMeetingLogEntity> findById(String id) {
        OaMeetingLogEntity entity = oaMeetingLogMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingLogEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingLogEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingLogEntity::getMeetingId, meetingId)
               .orderByDesc(OaMeetingLogEntity::getCreateTime);
        return oaMeetingLogMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingLogEntity entity) {
        oaMeetingLogMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingLogEntity entity) {
        return oaMeetingLogMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingLogMapper.deleteById(id) > 0;
    }
}
