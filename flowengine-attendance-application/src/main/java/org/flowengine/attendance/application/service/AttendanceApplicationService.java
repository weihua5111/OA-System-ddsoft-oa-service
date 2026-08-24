package org.flowengine.attendance.application.service;

import org.flowengine.attendance.application.dto.*;
import org.flowengine.attendance.domain.model.entity.AttendanceLocation;
import org.flowengine.attendance.domain.model.entity.AttendanceDailySummary;

import java.util.List;

/**
 * 考勤打卡应用服务接口
 */
public interface AttendanceApplicationService {

    // ==================== 打卡相关 ====================

    /**
     * 上班打卡
     */
    CheckInRecordResponseDTO checkIn(CheckInRequestDTO request, Long userId, String userName,
                                      Long deptId, String deptName, String ipAddress);

    /**
     * 下班打卡
     */
    void checkOut(CheckInRequestDTO request, Long userId, String userName,
                  Long deptId, String deptName, String ipAddress);

    /**
     * 外勤打卡
     */
    OutsideCheckInRecordResponseDTO outsideCheckIn(OutsideCheckInRequestDTO request, Long userId,
                                                   String userName, Long deptId, String deptName);

    /**
     * 获取用户当天打卡记录
     */
    List<CheckInRecordResponseDTO> getTodayCheckInRecords(Long userId);

    /**
     * 获取用户月度打卡记录
     */
    List<CheckInRecordResponseDTO> getMonthCheckInRecords(Long userId, String startDate, String endDate);

    /**
     * 获取用户外勤打卡记录
     */
    List<OutsideCheckInRecordResponseDTO> getOutsideCheckInRecords(Long userId, String startDate, String endDate);

    // ==================== 考勤统计 ====================

    /**
     * 获取考勤统计
     */
    AttendanceStatisticsResponseDTO getStatistics(Long userId, String startDate, String endDate);

    /**
     * 获取部门考勤统计
     */
    List<AttendanceStatisticsResponseDTO> getDeptStatistics(Long deptId, String startDate, String endDate);

    /**
     * 获取考勤汇总
     */
    List<AttendanceDailySummary> getAttendanceSummary(Long userId, String startDate, String endDate);

    // ==================== 考勤地点管理 ====================

    /**
     * 创建考勤地点
     */
    void createLocation(AttendanceLocationRequestDTO request, String operator);

    /**
     * 更新考勤地点
     */
    void updateLocation(AttendanceLocationRequestDTO request, String operator);

    /**
     * 删除考勤地点
     */
    void deleteLocation(Long id);

    /**
     * 获取考勤地点列表
     */
    List<AttendanceLocation> getLocationList();

    /**
     * 获取考勤地点详情
     */
    AttendanceLocation getLocationById(Long id);

    /**
     * 获取用户考勤地点
     */
    AttendanceLocation getUserLocation(Long userId);
}