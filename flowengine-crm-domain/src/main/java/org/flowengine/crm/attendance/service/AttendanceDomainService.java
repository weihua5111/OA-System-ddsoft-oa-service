package org.flowengine.crm.attendance.domain.service;

import org.flowengine.crm.attendance.domain.enums.CheckInTypeEnum;
import org.flowengine.crm.attendance.domain.entity.*;
import org.flowengine.crm.attendance.domain.repository.*;
import org.flowengine.common.core.exception.ServiceException;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 考勤领域服务
 */
public class AttendanceDomainService {

    private final AttendanceLocationRepository locationRepository;
    private final AttendanceGroupRepository groupRepository;
    private final AttendanceUserRepository userRepository;
    private final AttendanceRuleRepository ruleRepository;
    private final CheckInRecordRepository checkInRecordRepository;
    private final AttendanceDailySummaryRepository summaryRepository;
    private final AttendanceConfigRepository configRepository;

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    public AttendanceDomainService(
            AttendanceLocationRepository locationRepository,
            AttendanceGroupRepository groupRepository,
            AttendanceUserRepository userRepository,
            AttendanceRuleRepository ruleRepository,
            CheckInRecordRepository checkInRecordRepository,
            AttendanceDailySummaryRepository summaryRepository,
            AttendanceConfigRepository configRepository) {
        this.locationRepository = locationRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.ruleRepository = ruleRepository;
        this.checkInRecordRepository = checkInRecordRepository;
        this.summaryRepository = summaryRepository;
        this.configRepository = configRepository;
    }

    /**
     * 执行打卡
     */
    public CheckInRecord doCheckIn(Long userId, String userName, Long deptId, String deptName,
                                   String checkInType, String device, String ipAddress,
                                   Double actualLng, Double actualLat, String actualAddress) {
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
        String currentTime = LocalTime.now().format(TIME_FORMATTER);
        AttendanceGroup group = null;
        if (!isFreeUser && limitEnabled) {
            group = groupRepository.findByTimeRange(currentTime, currentTime);
            if (group == null) {
                throw new ServiceException("当前时间不在考勤时间段内");
            }
        }

        // 检查是否重复打卡
        String today = java.time.LocalDate.now().toString();
        if (checkInRecordRepository.existsByUserIdAndDate(userId, today)) {
            throw new ServiceException("今日已打卡");
        }

        // 计算考勤状态
        String status = "正常";
        Integer abnormalMinutes = 0;
        String shiftName = "";
        if (group != null) {
            AttendanceRule rule = ruleRepository.findById(group.getId());
            if (rule != null) {
                shiftName = rule.getRuleName();
                if (CheckInTypeEnum.CHECK_IN.getCode().equals(checkInType)) {
                    // 检查是否迟到
                    LocalTime workStart = LocalTime.parse(rule.getWorkStartTime());
                    LocalTime checkInTime = LocalTime.parse(currentTime);
                    if (checkInTime.isAfter(workStart.plusMinutes(rule.getLateAllowMinutes()))) {
                        status = "迟到";
                        abnormalMinutes = (int) java.time.Duration.between(workStart, checkInTime).toMinutes();
                    }
                } else {
                    // 检查是否早退
                    LocalTime workEnd = LocalTime.parse(rule.getWorkEndTime());
                    LocalTime checkOutTime = LocalTime.parse(currentTime);
                    if (checkOutTime.isBefore(workEnd.minusMinutes(rule.getEarlyLeaveAllowMinutes()))) {
                        status = "早退";
                        abnormalMinutes = (int) java.time.Duration.between(checkOutTime, workEnd).toMinutes();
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
        record.setCheckInType(checkInType);
        record.setCheckInTypeName(CheckInTypeEnum.getByCode(checkInType).getDescription());
        record.setStatus(status);
        record.setShiftName(shiftName);
        record.setAbnormalMinutes(abnormalMinutes);
        record.setDevice(device);
        record.setIpAddress(ipAddress);
        record.setActualLongitude(actualLng);
        record.setActualLatitude(actualLat);
        record.setActualAddress(actualAddress);
        record.setDelFlag("0");

        if (location != null) {
            record.setLocationId(location.getId());
        }
        if (group != null) {
            record.setGroupId(group.getId());
        }

        checkInRecordRepository.save(record);

        return record;
    }

    /**
     * 执行下班打卡
     */
    public void doCheckOut(Long userId, String currentTime) {
        String today = java.time.LocalDate.now().toString();
        CheckInRecord checkInRecord = checkInRecordRepository.findTodayCheckInByType(userId, today, "1");
        if (checkInRecord == null) {
            throw new ServiceException("今日未上班打卡");
        }

        checkInRecord.setCheckInType("2");
        checkInRecord.setCheckInTypeName(CheckInTypeEnum.CHECK_OUT.getDescription());
        checkInRecordRepository.update(checkInRecord);
    }

    /**
     * 是否为PC考勤用户
     */
    public boolean isPcUser(Long userId) {
        AttendanceUser user = userRepository.findByUserId(userId);
        return user != null && "1".equals(user.getUserType());
    }

    /**
     * 是否为自由打卡用户
     */
    public boolean isFreeUser(Long userId) {
        AttendanceUser user = userRepository.findByUserId(userId);
        return user != null && "2".equals(user.getUserType());
    }

    /**
     * 生成月度考勤汇总
     */
    public List<AttendanceDailySummary> generateMonthlySummary(Long userId, String startDate, String endDate) {
        List<CheckInRecord> records = checkInRecordRepository.findByUserIdAndDateRange(userId, startDate, endDate);

        // 按日期分组处理
        // 实际实现需要根据业务逻辑进行汇总计算
        return List.of();
    }
}