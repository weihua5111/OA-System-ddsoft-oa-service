package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.OutsideCheckInRecord;

import java.util.List;

/**
 * 外勤打卡记录仓储接口
 */
public interface OutsideCheckInRecordRepository {

    /**
     * 根据ID查询
     */
    OutsideCheckInRecord findById(Long id);

    /**
     * 根据用户ID查询外勤打卡记录
     */
    List<OutsideCheckInRecord> findByUserId(Long userId);

    /**
     * 查询用户某时间段内的外勤打卡记录
     */
    List<OutsideCheckInRecord> findByUserIdAndDateRange(Long userId, String startDate, String endDate);

    /**
     * 查询所有外勤打卡记录
     */
    List<OutsideCheckInRecord> findAll();

    /**
     * 保存外勤打卡记录
     */
    void save(OutsideCheckInRecord record);

    /**
     * 更新外勤打卡记录
     */
    void update(OutsideCheckInRecord record);

    /**
     * 删除外勤打卡记录
     */
    void deleteById(Long id);
}