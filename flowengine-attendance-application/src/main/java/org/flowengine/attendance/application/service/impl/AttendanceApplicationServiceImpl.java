package org.flowengine.attendance.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.attendance.application.dto.*;
import org.flowengine.attendance.application.service.AttendanceApplicationService;
import org.flowengine.attendance.domain.enums.CheckInTypeEnum;
import org.flowengine.attendance.domain.enums.DeviceTypeEnum;
import org.flowengine.attendance.domain.model.entity.*;
import org.flowengine.attendance.domain.repository.*;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 考勤打卡应用服务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class AttendanceApplicationServiceImpl implements AttendanceApplicationService {

    private final AttendanceLocationRepository locationRepository;
    private final AttendanceGroupRepository groupRepository;
    private final AttendanceUserRepository userRepository;
    private final AttendanceRuleRepository ruleRepository;
    private final CheckInRecordRepository checkInRecordRepository;
    private final AttendanceDailySummaryRepository summaryRepository;
    private final OutsideCheckInRecordRepository outsideCheckInRepository;
    private final AttendanceConfigRepository configRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    @Transactional
    public CheckInRecordResponseDTO checkIn(CheckInRequestDTO request, Long userId, String userName,
                                            Long deptId, String deptName, String ipAddress) {
        log.info("用户 {} 开始打卡，类型: {}", userId, request.getCheckInType());

        // 验证打卡时间限制
        boolean limitEnabled = "1".equals(configRepository.getLimitEnabled());

        // 检查是否是PC打卡用户
        boolean isPcUser = isPcUser(userId);

        // 检查是否是自由打卡用户
        boolean isFreeUser = isFreeUser(userId);

        // 获取考勤地点
        AttendanceLocation location = null;
        if (!isPcUser) {
            location = locationRepository.findByUserId(userId);
            if (location == null) {
                throw new ServiceException("用户未配置考勤地点");
            }
        }

        // 获取考勤组
        String currentTime = LocalDateTime.now().format(TIME_FORMATTER);
        AttendanceGroup group = null;
        if (!isFreeUser && limitEnabled) {
            group = groupRepository.findByTimeRange(currentTime, currentTime);
            if (group == null) {
                throw new ServiceException("当前时间不在考勤时间段内");
            }
        }

        // 检查是否重复打卡
        String today = LocalDateTime.now().format(DATE_FORMATTER);
        if (checkInRecordRepository.existsByUserIdAndDate(userId, today)) {
            throw new ServiceException("今日已打卡");
        }

        // 计算考勤状态
        String status = "正常";
        Integer abnormalMinutes = 0;
        String shiftName = "";
        if (group != null) {
            List<AttendanceRule> rules = ruleRepository.findByGroupId(group.getId());
            if (!rules.isEmpty()) {
                AttendanceRule rule = rules.get(0);
                shiftName = rule.getRuleName();
                if (CheckInTypeEnum.CHECK_IN.getCode().equals(request.getCheckInType())) {
                    // 检查是否迟到
                    LocalDateTime workStart = LocalDateTime.now()
                            .withHour(Integer.parseInt(rule.getWorkStartTime().substring(0, 2)))
                            .withMinute(Integer.parseInt(rule.getWorkStartTime().substring(3, 5)))
                            .withSecond(0);
                    LocalDateTime now = LocalDateTime.now();
                    if (now.isAfter(workStart.plusMinutes(rule.getLateAllowMinutes()))) {
                        status = "迟到";
                        abnormalMinutes = (int) java.time.Duration.between(workStart, now).toMinutes();
                    }
                }
            }
        }

        // 创建打卡记录
        CheckInRecord record = new CheckInRecord();
        record.setUserId(userId);
        record.setUserName(userName);
        record.setDeptId(deptId);
        record.setDeptName(deptName);
        record.setCheckInDate(today);
        record.setCheckInTime(currentTime);
        record.setCheckInType(request.getCheckInType());
        record.setCheckInTypeName(CheckInTypeEnum.getByCode(request.getCheckInType()).getDescription());
        record.setStatus(status);
        record.setShiftName(shiftName);
        record.setAbnormalMinutes(abnormalMinutes);
        record.setDevice(request.getDevice());
        record.setDeviceName(DeviceTypeEnum.getByCode(request.getDevice()).getDescription());
        record.setIpAddress(ipAddress);
        record.setActualAddress(request.getActualAddress());
        record.setActualLongitude(request.getActualLongitude());
        record.setActualLatitude(request.getActualLatitude());
        record.setDelFlag("0");

        if (location != null) {
            record.setLocationId(location.getId());
        }
        if (group != null) {
            record.setGroupId(group.getId());
        }

        checkInRecordRepository.save(record);

        log.info("用户 {} 打卡成功，记录ID: {}", userId, record.getId());
        return convertToResponseDTO(record);
    }

    @Override
    @Transactional
    public void checkOut(CheckInRequestDTO request, Long userId, String userName,
                         Long deptId, String deptName, String ipAddress) {
        log.info("用户 {} 开始下班打卡", userId);

        String today = LocalDateTime.now().format(DATE_FORMATTER);
        CheckInRecord record = checkInRecordRepository.findTodayCheckInByType(userId, today, "1");
        if (record == null) {
            throw new ServiceException("今日未上班打卡");
        }

        String currentTime = LocalDateTime.now().format(TIME_FORMATTER);

        // 检查是否早退
        String status = "正常";
        Integer abnormalMinutes = 0;
        if (record.getGroupId() != null) {
            List<AttendanceRule> rules = ruleRepository.findByGroupId(record.getGroupId());
            if (!rules.isEmpty()) {
                AttendanceRule rule = rules.get(0);
                LocalDateTime workEnd = LocalDateTime.now()
                        .withHour(Integer.parseInt(rule.getWorkEndTime().substring(0, 2)))
                        .withMinute(Integer.parseInt(rule.getWorkEndTime().substring(3, 5)))
                        .withSecond(0);
                LocalDateTime now = LocalDateTime.now();
                if (now.isBefore(workEnd.minusMinutes(rule.getEarlyLeaveAllowMinutes()))) {
                    status = "早退";
                    abnormalMinutes = (int) java.time.Duration.between(now, workEnd).toMinutes();
                }
            }
        }

        // 创建下班打卡记录
        CheckInRecord checkOutRecord = new CheckInRecord();
        checkOutRecord.setUserId(userId);
        checkOutRecord.setUserName(userName);
        checkOutRecord.setDeptId(deptId);
        checkOutRecord.setDeptName(deptName);
        checkOutRecord.setCheckInDate(today);
        checkOutRecord.setCheckInTime(currentTime);
        checkOutRecord.setCheckInType("2");
        checkOutRecord.setCheckInTypeName(CheckInTypeEnum.CHECK_OUT.getDescription());
        checkOutRecord.setStatus(status);
        checkOutRecord.setShiftName(record.getShiftName());
        checkOutRecord.setAbnormalMinutes(abnormalMinutes);
        checkOutRecord.setDevice(request.getDevice());
        checkOutRecord.setDeviceName(DeviceTypeEnum.getByCode(request.getDevice()).getDescription());
        checkOutRecord.setIpAddress(ipAddress);
        checkOutRecord.setActualAddress(request.getActualAddress());
        checkOutRecord.setActualLongitude(request.getActualLongitude());
        checkOutRecord.setActualLatitude(request.getActualLatitude());
        checkOutRecord.setLocationId(record.getLocationId());
        checkOutRecord.setGroupId(record.getGroupId());
        checkOutRecord.setDelFlag("0");

        checkInRecordRepository.save(checkOutRecord);

        log.info("用户 {} 下班打卡成功", userId);
    }

    @Override
    @Transactional
    public OutsideCheckInRecordResponseDTO outsideCheckIn(OutsideCheckInRequestDTO request, Long userId,
                                                          String userName, Long deptId, String deptName) {
        log.info("用户 {} 开始外勤打卡，类型: {}", userId, request.getCheckType());

        String today = LocalDateTime.now().format(DATE_FORMATTER);
        String currentTime = LocalDateTime.now().format(TIME_FORMATTER);

        OutsideCheckInRecord record = new OutsideCheckInRecord();
        record.setUserId(userId);
        record.setUserName(userName);
        record.setDeptId(deptId);
        record.setDeptName(deptName);
        record.setCheckType(request.getCheckType());
        record.setCheckTypeName(request.getCheckType());
        record.setCheckDate(today);
        record.setCheckTime(currentTime);
        record.setLocationName(request.getLocationName());
        record.setAddress(request.getAddress());
        record.setLongitude(request.getLongitude());
        record.setLatitude(request.getLatitude());
        record.setRemark(request.getRemark());
        record.setAttachments(request.getAttachments());
        record.setDelFlag("0");

        outsideCheckInRepository.save(record);

        log.info("用户 {} 外勤打卡成功，记录ID: {}", userId, record.getId());
        return convertToOutsideResponseDTO(record);
    }

    @Override
    public List<CheckInRecordResponseDTO> getTodayCheckInRecords(Long userId) {
        String today = LocalDateTime.now().format(DATE_FORMATTER);
        List<CheckInRecord> records = checkInRecordRepository.findByUserIdAndDate(userId, today);
        return records.stream().map(this::convertToResponseDTO).toList();
    }

    @Override
    public List<CheckInRecordResponseDTO> getMonthCheckInRecords(Long userId, String startDate, String endDate) {
        List<CheckInRecord> records = checkInRecordRepository.findByUserIdAndDateRange(userId, startDate, endDate);
        return records.stream().map(this::convertToResponseDTO).toList();
    }

    @Override
    public List<OutsideCheckInRecordResponseDTO> getOutsideCheckInRecords(Long userId, String startDate, String endDate) {
        List<OutsideCheckInRecord> records = outsideCheckInRepository.findByUserIdAndDateRange(userId, startDate, endDate);
        return records.stream().map(this::convertToOutsideResponseDTO).toList();
    }

    @Override
    public AttendanceStatisticsResponseDTO getStatistics(Long userId, String startDate, String endDate) {
        List<CheckInRecord> records = checkInRecordRepository.findByUserIdAndDateRange(userId, startDate, endDate);

        AttendanceStatisticsResponseDTO statistics = new AttendanceStatisticsResponseDTO();
        statistics.setUserId(userId);
        statistics.setNormalDays(0);
        statistics.setLateDays(0);
        statistics.setEarlyLeaveDays(0);
        statistics.setAbsentDays(0);
        statistics.setTotalLateMinutes(0);
        statistics.setTotalEarlyLeaveMinutes(0);

        for (CheckInRecord record : records) {
            if ("正常".equals(record.getStatus())) {
                statistics.setNormalDays(statistics.getNormalDays() + 1);
            } else if ("迟到".equals(record.getStatus())) {
                statistics.setLateDays(statistics.getLateDays() + 1);
                statistics.setTotalLateMinutes(statistics.getTotalLateMinutes() + record.getAbnormalMinutes());
            } else if ("早退".equals(record.getStatus())) {
                statistics.setEarlyLeaveDays(statistics.getEarlyLeaveDays() + 1);
                statistics.setTotalEarlyLeaveMinutes(statistics.getTotalEarlyLeaveMinutes() + record.getAbnormalMinutes());
            }
        }

        return statistics;
    }

    @Override
    public List<AttendanceStatisticsResponseDTO> getDeptStatistics(Long deptId, String startDate, String endDate) {
        List<CheckInRecord> records = checkInRecordRepository.findByDeptIdAndDateRange(deptId, startDate, endDate);

        return records.stream()
                .collect(java.util.stream.Collectors.groupingBy(CheckInRecord::getUserId))
                .values().stream()
                .map(userRecords -> {
                    AttendanceStatisticsResponseDTO statistics = new AttendanceStatisticsResponseDTO();
                    statistics.setUserId(userRecords.get(0).getUserId());
                    statistics.setUserName(userRecords.get(0).getUserName());
                    statistics.setNormalDays(0);
                    statistics.setLateDays(0);
                    statistics.setEarlyLeaveDays(0);
                    statistics.setAbsentDays(0);
                    statistics.setTotalLateMinutes(0);
                    statistics.setTotalEarlyLeaveMinutes(0);

                    for (CheckInRecord record : userRecords) {
                        if ("正常".equals(record.getStatus())) {
                            statistics.setNormalDays(statistics.getNormalDays() + 1);
                        } else if ("迟到".equals(record.getStatus())) {
                            statistics.setLateDays(statistics.getLateDays() + 1);
                            statistics.setTotalLateMinutes(statistics.getTotalLateMinutes() + record.getAbnormalMinutes());
                        } else if ("早退".equals(record.getStatus())) {
                            statistics.setEarlyLeaveDays(statistics.getEarlyLeaveDays() + 1);
                            statistics.setTotalEarlyLeaveMinutes(statistics.getTotalEarlyLeaveMinutes() + record.getAbnormalMinutes());
                        }
                    }

                    return statistics;
                })
                .toList();
    }

    @Override
    public List<AttendanceDailySummary> getAttendanceSummary(Long userId, String startDate, String endDate) {
        return summaryRepository.findByUserIdAndDateRange(userId, startDate, endDate);
    }

    @Override
    @Transactional
    public void createLocation(AttendanceLocationRequestDTO request, String operator) {
        AttendanceLocation location = new AttendanceLocation();
        location.setLocName(request.getLocName());
        location.setAddress(request.getAddress());
        location.setLongitude(request.getLongitude());
        location.setLatitude(request.getLatitude());
        location.setCheckRadius(request.getCheckRadius());
        location.setAllowOutside(request.getAllowOutside() != null ? request.getAllowOutside() : "0");
        location.setRemark(request.getRemark());
        location.setCreateBy(operator);
        location.setDelFlag("0");

        locationRepository.save(location);

        // 关联用户
        if (request.getUserIds() != null && !request.getUserIds().isEmpty()) {
            for (Long userId : request.getUserIds()) {
                AttendanceUser user = new AttendanceUser();
                user.setUserId(userId);
                user.setLocationId(location.getId());
                user.setUserType("1"); // 默认PC考勤用户
                user.setCreateBy(operator);
                user.setDelFlag("0");
                userRepository.save(user);
            }
        }
    }

    @Override
    @Transactional
    public void updateLocation(AttendanceLocationRequestDTO request, String operator) {
        AttendanceLocation location = locationRepository.findById(request.getId());
        if (location == null) {
            throw new ServiceException("考勤地点不存在");
        }

        location.setLocName(request.getLocName());
        location.setAddress(request.getAddress());
        location.setLongitude(request.getLongitude());
        location.setLatitude(request.getLatitude());
        location.setCheckRadius(request.getCheckRadius());
        location.setAllowOutside(request.getAllowOutside() != null ? request.getAllowOutside() : "0");
        location.setRemark(request.getRemark());
        location.setUpdateBy(operator);

        locationRepository.update(location);
    }

    @Override
    @Transactional
    public void deleteLocation(Long id) {
        locationRepository.deleteById(id);
    }

    @Override
    public List<AttendanceLocation> getLocationList() {
        return locationRepository.findAll();
    }

    @Override
    public AttendanceLocation getLocationById(Long id) {
        return locationRepository.findById(id);
    }

    @Override
    public AttendanceLocation getUserLocation(Long userId) {
        return locationRepository.findByUserId(userId);
    }

    // ==================== 私有方法 ====================

    private boolean isPcUser(Long userId) {
        AttendanceUser user = userRepository.findByUserId(userId);
        return user != null && "1".equals(user.getUserType());
    }

    private boolean isFreeUser(Long userId) {
        AttendanceUser user = userRepository.findByUserId(userId);
        return user != null && "2".equals(user.getUserType());
    }

    private CheckInRecordResponseDTO convertToResponseDTO(CheckInRecord record) {
        CheckInRecordResponseDTO dto = new CheckInRecordResponseDTO();
        dto.setId(record.getId());
        dto.setUserId(record.getUserId());
        dto.setUserName(record.getUserName());
        dto.setDeptId(record.getDeptId());
        dto.setDeptName(record.getDeptName());
        dto.setCheckInDate(record.getCheckInDate());
        dto.setCheckInTime(record.getCheckInTime());
        dto.setCheckInType(record.getCheckInType());
        dto.setCheckInTypeName(record.getCheckInTypeName());
        dto.setStatus(record.getStatus());
        dto.setShiftName(record.getShiftName());
        dto.setAbnormalMinutes(record.getAbnormalMinutes());
        dto.setDevice(record.getDevice());
        dto.setDeviceName(record.getDeviceName());
        dto.setIpAddress(record.getIpAddress());
        dto.setActualAddress(record.getActualAddress());
        dto.setActualLongitude(record.getActualLongitude());
        dto.setActualLatitude(record.getActualLatitude());
        dto.setCreateTime(record.getCreateTime() != null ? record.getCreateTime().format(DATE_TIME_FORMATTER) : null);
        return dto;
    }

    private OutsideCheckInRecordResponseDTO convertToOutsideResponseDTO(OutsideCheckInRecord record) {
        OutsideCheckInRecordResponseDTO dto = new OutsideCheckInRecordResponseDTO();
        dto.setId(record.getId());
        dto.setUserId(record.getUserId());
        dto.setUserName(record.getUserName());
        dto.setDeptId(record.getDeptId());
        dto.setDeptName(record.getDeptName());
        dto.setCheckType(record.getCheckType());
        dto.setCheckTypeName(record.getCheckTypeName());
        dto.setCheckDate(record.getCheckDate());
        dto.setCheckTime(record.getCheckTime());
        dto.setLocationName(record.getLocationName());
        dto.setAddress(record.getAddress());
        dto.setLongitude(record.getLongitude());
        dto.setLatitude(record.getLatitude());
        dto.setRemark(record.getRemark());
        dto.setAttachments(record.getAttachments());
        dto.setCreateTime(record.getCreateTime() != null ? record.getCreateTime().format(DATE_TIME_FORMATTER) : null);
        return dto;
    }
}