package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingPersonEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingPersonRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingPersonMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与人仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingPersonRepositoryAdapter implements OaMeetingPersonRepository {

    private final OaMeetingPersonMapper oaMeetingPersonMapper;

    @Override
    public Optional<OaMeetingPersonEntity> findById(String id) {
        OaMeetingPersonEntity entity = oaMeetingPersonMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingPersonEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingPersonEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingPersonEntity::getMeetingId, meetingId)
               .orderByAsc(OaMeetingPersonEntity::getCreateTime);
        return oaMeetingPersonMapper.selectList(wrapper);
    }

    @Override
    public Optional<OaMeetingPersonEntity> findByMeetingIdAndUserId(String meetingId, Long userId) {
        LambdaQueryWrapper<OaMeetingPersonEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingPersonEntity::getMeetingId, meetingId)
               .eq(OaMeetingPersonEntity::getUserId, userId);
        OaMeetingPersonEntity entity = oaMeetingPersonMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public String save(OaMeetingPersonEntity entity) {
        oaMeetingPersonMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingPersonEntity entity) {
        return oaMeetingPersonMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingPersonMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMeetingId(String meetingId) {
        return oaMeetingPersonMapper.deleteByMeetingId(meetingId) > 0;
    }

    @Override
    public Long countByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingPersonEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingPersonEntity::getMeetingId, meetingId);
        return oaMeetingPersonMapper.selectCount(wrapper);
    }
}
