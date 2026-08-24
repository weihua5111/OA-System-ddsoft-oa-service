package org.flowengine.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.attendance.domain.model.entity.CheckInRecord;
import org.flowengine.attendance.domain.repository.CheckInRecordRepository;
import org.flowengine.attendance.infrastructure.mapper.CheckInRecordMapper;
import org.flowengine.attendance.infrastructure.persistence.po.CheckInRecordPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 打卡记录仓储实现
 */
@Repository
@RequiredArgsConstructor
public class CheckInRecordRepositoryImpl implements CheckInRecordRepository {

    private final CheckInRecordMapper checkInMapper;

    @Override
    public CheckInRecord findById(Long id) {
        CheckInRecordPO po = checkInMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public List<CheckInRecord> findByUserIdAndDate(Long userId, String checkDate) {
        List<CheckInRecordPO> list = checkInMapper.findByUserIdAndDate(userId, checkDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public CheckInRecord findTodayCheckIn(Long userId, String checkDate) {
        CheckInRecordPO po = checkInMapper.findTodayCheckIn(userId, checkDate);
        return convertToEntity(po);
    }

    @Override
    public CheckInRecord findTodayCheckInByType(Long userId, String checkDate, String checkInType) {
        CheckInRecordPO po = checkInMapper.findTodayCheckInByType(userId, checkDate, checkInType);
        return convertToEntity(po);
    }

    @Override
    public List<CheckInRecord> findByUserIdAndDateRange(Long userId, String startDate, String endDate) {
        List<CheckInRecordPO> list = checkInMapper.findByUserIdAndDateRange(userId, startDate, endDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<CheckInRecord> findByDeptIdAndDateRange(Long deptId, String startDate, String endDate) {
        List<CheckInRecordPO> list = checkInMapper.findByDeptIdAndDateRange(deptId, startDate, endDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<CheckInRecord> findAll() {
        List<CheckInRecordPO> list = checkInMapper.selectList(null);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(CheckInRecord record) {
        CheckInRecordPO po = convertToPO(record);
        checkInMapper.insert(po);
        record.setId(po.getId());
    }

    @Override
    public void update(CheckInRecord record) {
        CheckInRecordPO po = convertToPO(record);
        checkInMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        checkInMapper.deleteById(id);
    }

    @Override
    public boolean existsByUserIdAndDate(Long userId, String checkDate) {
        return checkInMapper.existsByUserIdAndDate(userId, checkDate);
    }

    @Override
    public void saveAll(List<CheckInRecord> records) {
        List<CheckInRecordPO> list = records.stream().map(this::convertToPO).toList();
        list.forEach(checkInMapper::insert);
    }

    private CheckInRecord convertToEntity(CheckInRecordPO po) {
        if (po == null) {
            return null;
        }
        CheckInRecord entity = new CheckInRecord();
        entity.setId(po.getId());
        entity.setLocationId(po.getLocationId());
        entity.setRuleId(po.getRuleId());
        entity.setGroupId(po.getGroupId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setCheckInDate(po.getCheckInDate());
        entity.setCheckInTime(po.getCheckInTime());
        entity.setCheckInType(po.getCheckInType());
        entity.setCheckInTypeName(po.getCheckInTypeName());
        entity.setStatus(po.getStatus());
        entity.setShiftName(po.getShiftName());
        entity.setAbnormalMinutes(po.getAbnormalMinutes());
        entity.setDevice(po.getDevice());
        entity.setDeviceName(po.getDeviceName());
        entity.setIpAddress(po.getIpAddress());
        entity.setActualAddress(po.getActualAddress());
        entity.setActualLongitude(po.getActualLongitude());
        entity.setActualLatitude(po.getActualLatitude());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setRemark(po.getRemark());
        return entity;
    }

    private CheckInRecordPO convertToPO(CheckInRecord entity) {
        CheckInRecordPO po = new CheckInRecordPO();
        po.setId(entity.getId());
        po.setLocationId(entity.getLocationId());
        po.setRuleId(entity.getRuleId());
        po.setGroupId(entity.getGroupId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setCheckInDate(entity.getCheckInDate());
        po.setCheckInTime(entity.getCheckInTime());
        po.setCheckInType(entity.getCheckInType());
        po.setCheckInTypeName(entity.getCheckInTypeName());
        po.setStatus(entity.getStatus());
        po.setShiftName(entity.getShiftName());
        po.setAbnormalMinutes(entity.getAbnormalMinutes());
        po.setDevice(entity.getDevice());
        po.setDeviceName(entity.getDeviceName());
        po.setIpAddress(entity.getIpAddress());
        po.setActualAddress(entity.getActualAddress());
        po.setActualLongitude(entity.getActualLongitude());
        po.setActualLatitude(entity.getActualLatitude());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setRemark(entity.getRemark());
        return po;
    }
}