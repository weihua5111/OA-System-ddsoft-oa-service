package org.flowengine.attendance.domain.repository;

import org.flowengine.attendance.domain.model.entity.CheckInRecord;

import java.util.List;

/**
 * 打卡记录仓储接口
 */
public interface CheckInRecordRepository {

    /**
     * 根据ID查询
     */
    CheckInRecord findById(Long id);

    /**
     * 根据用户ID和日期查询打卡记录
     */
    List<CheckInRecord> findByUserIdAndDate(Long userId, String checkDate);

    /**
     * 查询用户当天打卡记录
     */
    CheckInRecord findTodayCheckIn(Long userId, String checkDate);

    /**
     * 查询用户当天上班打卡
     */
    CheckInRecord findTodayCheckInByType(Long userId, String checkDate, String checkInType);

    /**
     * 查询用户某时间段内的打卡记录
     */
    List<CheckInRecord> findByUserIdAndDateRange(Long userId, String startDate, String endDate);

    /**
     * 查询部门某时间段内的打卡记录
     */
    List<CheckInRecord> findByDeptIdAndDateRange(Long deptId, String startDate, String endDate);

    /**
     * 查询所有打卡记录
     */
    List<CheckInRecord> findAll();

    /**
     * 保存打卡记录
     */
    void save(CheckInRecord record);

    /**
     * 更新打卡记录
     */
    void update(CheckInRecord record);

    /**
     * 删除打卡记录
     */
    void deleteById(Long id);

    /**
     * 检查是否已打卡
     */
    boolean existsByUserIdAndDate(Long userId, String checkDate);

    /**
     * 批量保存打卡记录
     */
    void saveAll(List<CheckInRecord> records);
}