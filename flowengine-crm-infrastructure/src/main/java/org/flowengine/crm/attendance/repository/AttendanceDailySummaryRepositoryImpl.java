package org.flowengine.crm.attendance.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.crm.attendance.domain.entity.AttendanceDailySummary;
import org.flowengine.crm.attendance.domain.repository.AttendanceDailySummaryRepository;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceDailySummaryMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceDailySummaryPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 每日考勤汇总仓储实现
 */
@Repository
@RequiredArgsConstructor
public class AttendanceDailySummaryRepositoryImpl implements AttendanceDailySummaryRepository {

    private final AttendanceDailySummaryMapper summaryMapper;

    @Override
    public AttendanceDailySummary findById(Long id) {
        AttendanceDailySummaryPO po = summaryMapper.selectById(id);
        return convertToEntity(po);
    }

    @Override
    public AttendanceDailySummary findByUserIdAndDate(Long userId, String checkDate) {
        AttendanceDailySummaryPO po = summaryMapper.findByUserIdAndDate(userId, checkDate);
        return convertToEntity(po);
    }

    @Override
    public List<AttendanceDailySummary> findByUserIdAndDateRange(Long userId, String startDate, String endDate) {
        List<AttendanceDailySummaryPO> list = summaryMapper.findByUserIdAndDateRange(userId, startDate, endDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<AttendanceDailySummary> findByDeptIdAndDateRange(Long deptId, String startDate, String endDate) {
        List<AttendanceDailySummaryPO> list = summaryMapper.findByDeptIdAndDateRange(deptId, startDate, endDate);
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public List<AttendanceDailySummary> findByDateRangeForStatistics(Long userId, String startDate, String endDate,
                                                                    int limit) {
        // 走 Mapper 的 SELECT * 版本而不是 LambdaQueryWrapper：
        // LambdaQueryWrapper 会生成显式列清单，其中包含 absent 列，
        // 而 absent 是 jsqlparser 5.2 的保留字 ⇒ 租户拦截器解析失败 ⇒ 接口 500。
        // 细节见 AttendanceDailySummaryMapper#findByDateRangeForStatistics 的注释。
        List<AttendanceDailySummaryPO> list = summaryMapper.findByDateRangeForStatistics(
                userId, startDate, endDate, Math.max(limit, 1));
        return list.stream().map(this::convertToEntity).toList();
    }

    @Override
    public void save(AttendanceDailySummary summary) {
        AttendanceDailySummaryPO po = convertToPO(summary);
        summaryMapper.insert(po);
        summary.setId(po.getId());
    }

    @Override
    public void update(AttendanceDailySummary summary) {
        AttendanceDailySummaryPO po = convertToPO(summary);
        summaryMapper.updateById(po);
    }

    @Override
    public void saveAll(List<AttendanceDailySummary> summaries) {
        summaries.forEach(this::save);
    }

    private AttendanceDailySummary convertToEntity(AttendanceDailySummaryPO po) {
        if (po == null) {
            return null;
        }
        AttendanceDailySummary entity = new AttendanceDailySummary();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setCheckDate(po.getCheckDate());
        entity.setCheckInTime(po.getCheckInTime());
        entity.setCheckOutTime(po.getCheckOutTime());
        entity.setCheckInStatus(po.getCheckInStatus());
        entity.setCheckOutStatus(po.getCheckOutStatus());
        entity.setLocationId(po.getLocationId());
        entity.setGroupId(po.getGroupId());
        entity.setAbsent(po.getAbsent());
        entity.setLateMinutes(po.getLateMinutes());
        entity.setEarlyLeaveMinutes(po.getEarlyLeaveMinutes());
        entity.setCompleteCheck(po.getCompleteCheck());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    private AttendanceDailySummaryPO convertToPO(AttendanceDailySummary entity) {
        AttendanceDailySummaryPO po = new AttendanceDailySummaryPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setCheckDate(entity.getCheckDate());
        po.setCheckInTime(entity.getCheckInTime());
        po.setCheckOutTime(entity.getCheckOutTime());
        po.setCheckInStatus(entity.getCheckInStatus());
        po.setCheckOutStatus(entity.getCheckOutStatus());
        po.setLocationId(entity.getLocationId());
        po.setGroupId(entity.getGroupId());
        po.setAbsent(entity.getAbsent());
        po.setLateMinutes(entity.getLateMinutes());
        po.setEarlyLeaveMinutes(entity.getEarlyLeaveMinutes());
        po.setCompleteCheck(entity.getCompleteCheck());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }
}