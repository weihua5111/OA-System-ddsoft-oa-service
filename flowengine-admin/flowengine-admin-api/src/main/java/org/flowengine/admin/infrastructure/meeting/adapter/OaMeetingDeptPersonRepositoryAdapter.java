package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptPersonEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingDeptPersonRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingDeptPersonMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议部门人员仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingDeptPersonRepositoryAdapter implements OaMeetingDeptPersonRepository {

    private final OaMeetingDeptPersonMapper oaMeetingDeptPersonMapper;

    @Override
    public Optional<OaMeetingDeptPersonEntity> findById(String id) {
        OaMeetingDeptPersonEntity entity = oaMeetingDeptPersonMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingDeptPersonEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingDeptPersonEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingDeptPersonEntity::getMeetingId, meetingId)
               .orderByAsc(OaMeetingDeptPersonEntity::getCreateTime);
        return oaMeetingDeptPersonMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingDeptPersonEntity entity) {
        oaMeetingDeptPersonMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingDeptPersonEntity entity) {
        return oaMeetingDeptPersonMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingDeptPersonMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingDeptPersonEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingDeptPersonEntity::getMeetingId, meetingId);
        return oaMeetingDeptPersonMapper.delete(wrapper) > 0;
    }
}
