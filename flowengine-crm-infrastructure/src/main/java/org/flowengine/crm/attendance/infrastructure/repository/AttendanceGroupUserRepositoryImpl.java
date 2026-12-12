package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceGroupUser;
import org.flowengine.crm.attendance.domain.repository.AttendanceGroupUserRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupUserMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupUserPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 考勤组用户关联仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceGroupUserRepositoryImpl implements AttendanceGroupUserRepository {

    private final AttendanceGroupUserMapper groupUserMapper;

    @Override
    public AttendanceGroupUser findById(Long id) {
        AttendanceGroupUserPO po = groupUserMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceGroupUser> findByUuid(String uuid) {
        List<AttendanceGroupUserPO> list = groupUserMapper.findByUuid(uuid);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<AttendanceGroupUser> findByUserId(Long userId) {
        // 真实查询：按 user_id 过滤未删除的关联记录
        List<AttendanceGroupUserPO> list = groupUserMapper.findByUserId(userId);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceGroupUser groupUser) {
        AttendanceGroupUserPO po = convertToPO(groupUser);
        groupUserMapper.insert(po);
        groupUser.setId(po.getId());
    }

    @Override
    public void deleteById(Long id) {
        groupUserMapper.deleteById(id);
    }

    @Override
    public boolean existsByUserId(Long userId) {
        return groupUserMapper.existsByUserId(userId);
    }

    private AttendanceGroupUser convertToEntity(AttendanceGroupUserPO po) {
        if (po == null) {
            return null;
        }
        AttendanceGroupUser entity = new AttendanceGroupUser();
        entity.setId(po.getId());
        entity.setUuid(po.getUuid());
        entity.setUserId(po.getUserId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private AttendanceGroupUserPO convertToPO(AttendanceGroupUser entity) {
        AttendanceGroupUserPO po = new AttendanceGroupUserPO();
        po.setId(entity.getId());
        po.setUuid(entity.getUuid());
        po.setUserId(entity.getUserId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}