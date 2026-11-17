package org.flowengine.crm.attendance.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.CheckInRecord;
import org.flowengine.crm.attendance.domain.repository.CheckInRecordRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.CheckInRecordMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.CheckInRecordPO;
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
    public List<CheckInRecord> findByDateRangeForStatistics(Long deptId, Long userId, String startDate, String endDate,
                                                             int limit) {
        LambdaQueryWrapper<CheckInRecordPO> wrapper = new LambdaQueryWrapper<>();
        // check_in_date 是 yyyy-MM-dd 的字符串列，字典序与时间序一致，直接做范围比较即可
        wrapper.ge(startDate != null && !startDate.isBlank(), CheckInRecordPO::getCheckInDate, startDate)
                .le(endDate != null && !endDate.isBlank(), CheckInRecordPO::getCheckInDate, endDate)
                .eq(deptId != null, CheckInRecordPO::getDeptId, deptId)
                .eq(userId != null, CheckInRecordPO::getUserId, userId)
                // 排序键与日汇总查询保持一致（人员优先）：两边都用同一个行数上限截断时，
                // 覆盖到的是同一批人，不会出现「有人有明细却缺日汇总」的半截数据
                .orderByAsc(CheckInRecordPO::getUserId)
                .orderByAsc(CheckInRecordPO::getCheckInDate)
                .orderByAsc(CheckInRecordPO::getCheckInTime);
        // 行数上限交给 Page 承载：LIMIT 由 MyBatis-Plus 的 PaginationInnerInterceptor 追加，
        // 不写 @Select 也不拼裸 SQL；关掉 count 查询避免为了一次取数多打一条 COUNT
        Page<CheckInRecordPO> page = new Page<>(1, Math.max(limit, 1));
        page.setSearchCount(false);
        List<CheckInRecordPO> list = checkInMapper.selectPage(page, wrapper).getRecords();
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