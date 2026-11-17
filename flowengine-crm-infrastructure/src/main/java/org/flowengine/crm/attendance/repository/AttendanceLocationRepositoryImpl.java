package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceLocation;
import org.flowengine.crm.attendance.domain.repository.AttendanceLocationRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceLocationMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceLocationPO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 考勤地点仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceLocationRepositoryImpl implements AttendanceLocationRepository {

    private final AttendanceLocationMapper locationMapper;

    @Override
    public AttendanceLocation findById(Long id) {
        AttendanceLocationPO po = locationMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public AttendanceLocation findByUserId(Long userId) {
        // 查询用户关联的考勤地点
        LambdaQueryWrapper<AttendanceLocationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceLocationPO::getDelFlag, "0");
        List<AttendanceLocationPO> list = locationMapper.selectList(wrapper);
        // 简化实现，实际应关联用户表查询
        return list.isEmpty() ? null : convertToEntity(list.get(0));
    }

    @Override
    public List<AttendanceLocation> findAll() {
        LambdaQueryWrapper<AttendanceLocationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceLocationPO::getDelFlag, "0");
        List<AttendanceLocationPO> list = locationMapper.selectList(wrapper);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceLocation location) {
        AttendanceLocationPO po = convertToPO(location);
        locationMapper.insert(po);
        location.setId(po.getId());
    }

    @Override
    public void update(AttendanceLocation location) {
        AttendanceLocationPO po = convertToPO(location);
        locationMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        locationMapper.deleteById(id);
    }

    @Override
    public AttendanceLocation findByName(String name) {
        LambdaQueryWrapper<AttendanceLocationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AttendanceLocationPO::getLocName, name)
               .eq(AttendanceLocationPO::getDelFlag, "0");
        AttendanceLocationPO po = locationMapper.selectOne(wrapper);
        return convertToEntity(po);
    }

    private AttendanceLocation convertToEntity(AttendanceLocationPO po) {
        if (po == null) {
            return null;
        }
        AttendanceLocation entity = new AttendanceLocation();
        entity.setId(po.getId());
        entity.setLocName(po.getLocName());
        entity.setAddress(po.getAddress());
        entity.setLongitude(po.getLongitude());
        entity.setLatitude(po.getLatitude());
        entity.setCheckRadius(po.getCheckRadius());
        entity.setAllowOutside(po.getAllowOutside());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setRemark(po.getRemark());
        return entity;
    }

    private AttendanceLocationPO convertToPO(AttendanceLocation entity) {
        AttendanceLocationPO po = new AttendanceLocationPO();
        po.setId(entity.getId());
        po.setLocName(entity.getLocName());
        po.setAddress(entity.getAddress());
        po.setLongitude(entity.getLongitude());
        po.setLatitude(entity.getLatitude());
        po.setCheckRadius(entity.getCheckRadius());
        po.setAllowOutside(entity.getAllowOutside());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setRemark(entity.getRemark());
        return po;
    }
}