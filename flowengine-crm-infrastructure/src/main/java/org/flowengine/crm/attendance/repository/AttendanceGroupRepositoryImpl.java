package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceGroup;
import org.flowengine.crm.attendance.domain.repository.AttendanceGroupRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 考勤组仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceGroupRepositoryImpl implements AttendanceGroupRepository {

    private final AttendanceGroupMapper groupMapper;

    @Override
    public AttendanceGroup findById(Long id) {
        AttendanceGroupPO po = groupMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public AttendanceGroup findByUuid(String uuid) {
        LambdaQueryWrapper<AttendanceGroupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceGroupPO::getUuid, uuid)
               .eq(AttendanceGroupPO::getDelFlag, "0");
        AttendanceGroupPO po = groupMapper.selectOne(wrapper);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceGroup> findByUserId(Long userId) {
        // 简化实现，实际应关联 attendance_group_user 表查询
        LambdaQueryWrapper<AttendanceGroupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceGroupPO::getDelFlag, "0")
               .eq(AttendanceGroupPO::getEnable, "1");
        List<AttendanceGroupPO> list = groupMapper.selectList(wrapper);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public AttendanceGroup findByTimeRange(String startTime, String endTime) {
        // startTime/endTime 都真正参与过滤：组时间段须覆盖整个查询区间
        AttendanceGroupPO po = groupMapper.findByTimeRange(startTime, endTime);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceGroup> findAll() {
        LambdaQueryWrapper<AttendanceGroupPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceGroupPO::getDelFlag, "0");
        List<AttendanceGroupPO> list = groupMapper.selectList(wrapper);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceGroup group) {
        AttendanceGroupPO po = convertToPO(group);
        groupMapper.insert(po);
        group.setId(po.getId());
    }

    @Override
    public void update(AttendanceGroup group) {
        AttendanceGroupPO po = convertToPO(group);
        groupMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        groupMapper.deleteById(id);
    }

    @Override
    public boolean existsTimeConflict(String startTime, String endTime, Long excludeId) {
        return groupMapper.existsTimeConflict(startTime, endTime, excludeId);
    }

    private AttendanceGroup convertToEntity(AttendanceGroupPO po) {
        if (po == null) {
            return null;
        }
        AttendanceGroup entity = new AttendanceGroup();
        entity.setId(po.getId());
        entity.setGroupName(po.getGroupName());
        entity.setUuid(po.getUuid());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setEnable(po.getEnable());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private AttendanceGroupPO convertToPO(AttendanceGroup entity) {
        AttendanceGroupPO po = new AttendanceGroupPO();
        po.setId(entity.getId());
        po.setGroupName(entity.getGroupName());
        po.setUuid(entity.getUuid());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setEnable(entity.getEnable());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}