package org.flowengine.crm.attendance.domain.repository;

import org.flowengine.crm.attendance.domain.entity.CheckInRecord;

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
     * 20261031-chenweihua 管理端全员考勤统计用：一次查回区间内（可按部门过滤）的打卡明细。
     *
     * <p>为什么不能复用 {@link #findByDeptIdAndDateRange(Long, String, String)}：全员查询要支持「不限部门」，
     * 而且必须带行数上限 —— 明细表在「全员 + 整月」下很容易堆到几万行，不封顶会把整个区间拉进 JVM。</p>
     *
     * @param deptId 部门ID，为空表示不限部门
     * @param userId 用户ID，为空表示不限人员
     * @param startDate 开始日期 yyyy-MM-dd（含），为空表示不限
     * @param endDate 结束日期 yyyy-MM-dd（含），为空表示不限
     * @param limit 行数上限
     * @return 命中上限内的打卡明细（按人员、日期、时间升序）
     */
    List<CheckInRecord> findByDateRangeForStatistics(Long deptId, Long userId, String startDate, String endDate, int limit);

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