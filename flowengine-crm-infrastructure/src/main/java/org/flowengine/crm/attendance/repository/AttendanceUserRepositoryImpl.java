package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceUser;
import org.flowengine.crm.attendance.domain.repository.AttendanceUserRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceUserMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceUserPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 考勤用户仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceUserRepositoryImpl implements AttendanceUserRepository {

    private final AttendanceUserMapper userMapper;

    @Override
    public AttendanceUser findById(Long id) {
        AttendanceUserPO po = userMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public AttendanceUser findByUserId(Long userId) {
        AttendanceUserPO po = userMapper.findByUserId(userId);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceUser> findByUserType(String userType) {
        List<AttendanceUserPO> list = userMapper.findByUserType(userType);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<AttendanceUser> findByLocationId(Long locationId) {
        // 真实查询：按 location_id 过滤未删除的考勤用户
        List<AttendanceUserPO> list = userMapper.findByLocationId(locationId);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceUser user) {
        AttendanceUserPO po = convertToPO(user);
        userMapper.insert(po);
        user.setId(po.getId());
    }

    @Override
    public void saveAll(List<AttendanceUser> users) {
        List<AttendanceUserPO> list = users.stream().map(this::convertToPO).toList();
        list.forEach(userMapper::insert);
    }

    @Override
    public void update(AttendanceUser user) {
        AttendanceUserPO po = convertToPO(user);
        userMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        userMapper.deleteById(id);
    }

    @Override
    public boolean existsByUserId(Long userId) {
        return userMapper.existsByUserId(userId);
    }

    @Override
    public boolean existsByUserIdAndLocationId(Long userId, Long locationId) {
        return userMapper.existsByUserIdAndLocationId(userId, locationId);
    }

    private AttendanceUser convertToEntity(AttendanceUserPO po) {
        if (po == null) {
            return null;
        }
        AttendanceUser entity = new AttendanceUser();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setLocationId(po.getLocationId());
        entity.setUserType(po.getUserType());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private AttendanceUserPO convertToPO(AttendanceUser entity) {
        AttendanceUserPO po = new AttendanceUserPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setLocationId(entity.getLocationId());
        po.setUserType(entity.getUserType());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}