package org.flowengine.admin.infrastructure.meeting.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.meeting.entity.OaMeetingDeptEntity;
import org.flowengine.admin.domain.model.meeting.repository.OaMeetingDeptRepository;
import org.flowengine.admin.infrastructure.meeting.mapper.OaMeetingDeptMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 会议参与部门仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class OaMeetingDeptRepositoryAdapter implements OaMeetingDeptRepository {

    private final OaMeetingDeptMapper oaMeetingDeptMapper;

    @Override
    public Optional<OaMeetingDeptEntity> findById(String id) {
        OaMeetingDeptEntity entity = oaMeetingDeptMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<OaMeetingDeptEntity> findByMeetingId(String meetingId) {
        LambdaQueryWrapper<OaMeetingDeptEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaMeetingDeptEntity::getMeetingId, meetingId)
               .orderByAsc(OaMeetingDeptEntity::getCreateTime);
        return oaMeetingDeptMapper.selectList(wrapper);
    }

    @Override
    public String save(OaMeetingDeptEntity entity) {
        oaMeetingDeptMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(OaMeetingDeptEntity entity) {
        return oaMeetingDeptMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(String id) {
        return oaMeetingDeptMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMeetingId(String meetingId) {
        return oaMeetingDeptMapper.deleteByMeetingId(meetingId) > 0;
    }
}
