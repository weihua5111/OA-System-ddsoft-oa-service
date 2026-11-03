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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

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

    /**
     * 20261031-chenweihua 管理端全员考勤汇总的打卡状态字面量。
     *
     * <p>为什么不在枚举里：打卡明细里的 status 是历史写入的字符串字面量，
     * 这里只做「同一口径的字面量归到同一类」的归并，改枚举等于改历史数据的含义。</p>
     */
    private static final String STATUS_NORMAL = "正常";
    private static final String STATUS_LATE = "迟到";
    private static final String STATUS_EARLY_LEAVE = "早退";
    private static final String STATUS_ABNORMAL = "异常";

    /**
     * 打卡类型：1-上班打卡 2-下班打卡。
     */
    private static final String CHECK_IN_TYPE_ON_WORK = "1";
    private static final String CHECK_IN_TYPE_OFF_WORK = "2";

    /**
     * 20261031-chenweihua 管理端全员考勤汇总的行数上限。
     *
     * <p>为什么必须有上限：打卡记录是明细表（每人每天上下班各一条），
     * 「全员 + 整月」很容易堆到几万行，不封顶就是一次性把整个区间的明细拉进 JVM。</p>
     *
     * <p>为什么取 50000：按每人每天 2 条明细估算，50000 ≈ 800 人 × 31 天 × 2 条，
     * 够覆盖一个中等规模部门一个月的全量；再大就得靠 deptId 缩小范围。
     * 打卡明细与日汇总用同一个上限、同一套排序（人员优先）：
     * 日汇总每人每天只有 1 行，同样上限下它覆盖的人一定不少于明细，
     * 所以不会出现「有人有明细却缺日汇总」的半截数据。</p>
     */
    private static final int USER_SUMMARY_MAX_ROWS = 50000;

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
    public List<AttendanceUserSummaryDTO> getUserSummaries(Long deptId, Long userId, String startDate, String endDate) {
        // 两次查询把区间内的数据全取回来，内存里按人分组。
        // 不能「先查部门名单再对每个人各查一次考勤」：那是 N+1，人一多就是几十上百次查询
        List<CheckInRecord> records = checkInRecordRepository.findByDateRangeForStatistics(
                deptId, userId, startDate, endDate, USER_SUMMARY_MAX_ROWS);
        List<AttendanceDailySummary> summaries = summaryRepository.findByDateRangeForStatistics(
                userId, startDate, endDate, USER_SUMMARY_MAX_ROWS);
        if (records.size() >= USER_SUMMARY_MAX_ROWS || summaries.size() >= USER_SUMMARY_MAX_ROWS) {
            log.warn("[全员考勤汇总] 命中行数上限 {}（打卡明细 {} 行 / 日汇总 {} 行），本次结果已截断，"
                            + "请缩小日期区间或按部门过滤", USER_SUMMARY_MAX_ROWS, records.size(), summaries.size());
        }

        // 人员口径由打卡明细决定：日汇总没有 dept_id，按部门筛选时只能靠明细里的 dept_id 定人，
        // 再从日汇总里挑这些人的行
        Map<Long, List<CheckInRecord>> recordsByUser = records.stream()
                .collect(Collectors.groupingBy(CheckInRecord::getUserId, TreeMap::new, Collectors.toList()));
        Map<Long, Map<String, AttendanceDailySummary>> summariesByUser = summaries.stream()
                .collect(Collectors.groupingBy(AttendanceDailySummary::getUserId,
                        Collectors.toMap(AttendanceDailySummary::getCheckDate, s -> s, (a, b) -> a)));

        List<AttendanceUserSummaryDTO> result = new ArrayList<>(recordsByUser.size());
        // 20261031-chenweihua：人员口径取「打卡明细 ∪ 日汇总」——
        // 只按打卡明细定人的话，**整段区间一次都没打过卡**（全勤缺卡）的人不会出现在结果里，
        // 页面上看这个人像是不存在，而事实是他在、只是天天缺卡。
        // 但按部门筛选时不能这么做：日汇总表没有 dept_id，无法判断这些人属于哪个部门，
        // 硬塞进来等于让「按部门筛选」返回不属于该部门的人 —— 此时仍以打卡明细定人。
        Set<Long> userIds = new TreeSet<>(recordsByUser.keySet());
        if (deptId == null) {
            userIds.addAll(summariesByUser.keySet());
        }
        for (Long id : userIds) {
            result.add(buildUserSummary(id, recordsByUser.getOrDefault(id, List.of()),
                    summariesByUser.get(id)));
        }
        return result;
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

    /**
     * 20261031-chenweihua 把一个人的区间内明细汇总成「每人一条 + 每天一条」。
     *
     * <p>为什么不能照抄 {@link #getStatistics(Long, String, String)} 的逐条累加：
     * 打卡明细一天有上下班两条，两条都正常时按条累加会把「1 个正常天」算成 2 天，
     * 页面上的色点是按天画的，数字对不上。这里一律按天去重。</p>
     */
    private AttendanceUserSummaryDTO buildUserSummary(Long userId, List<CheckInRecord> userRecords,
                                                      Map<String, AttendanceDailySummary> userSummaries) {
        AttendanceUserSummaryDTO dto = new AttendanceUserSummaryDTO();
        dto.setUserId(userId == null ? null : String.valueOf(userId));

        // 人名与部门只能从打卡明细里取：日汇总表既没有 user_name 也没有 dept_id
        String userName = null;
        String deptId = null;
        String deptName = null;
        for (CheckInRecord record : userRecords) {
            if (userName == null) {
                userName = record.getUserName();
            }
            if (deptId == null && record.getDeptId() != null) {
                deptId = String.valueOf(record.getDeptId());
            }
            if (deptName == null) {
                deptName = record.getDeptName();
            }
        }
        dto.setUserName(userName);
        dto.setDeptId(deptId);
        dto.setDeptName(deptName);

        // 按天分组：一天一条汇总，上下班两条记录不能算成两天
        Map<String, List<CheckInRecord>> recordsByDate = userRecords.stream()
                .collect(Collectors.groupingBy(CheckInRecord::getCheckInDate, TreeMap::new, Collectors.toList()));

        // 展示的日期 = 有打卡记录的日期 ∪ 日汇总里有行的日期。
        // 缺卡日只有日汇总、没有打卡记录，所以必须把日汇总的日期也并进来；
        // 整段区间没有任何记录的日子（周末之类）不在任何一个集合里，自然不会出现
        SortedSet<String> dates = new TreeSet<>(recordsByDate.keySet());
        if (userSummaries != null) {
            dates.addAll(userSummaries.keySet());
        }

        List<AttendanceDaySummaryDTO> days = new ArrayList<>(dates.size());
        int normalDays = 0;
        int lateDays = 0;
        int earlyLeaveDays = 0;
        int absentDays = 0;
        int totalLateMinutes = 0;
        int totalEarlyLeaveMinutes = 0;

        for (String date : dates) {
            DayAggregate aggregate = buildDayAggregate(date, recordsByDate.get(date),
                    userSummaries == null ? null : userSummaries.get(date));
            AttendanceDaySummaryDTO day = aggregate.dto();
            days.add(day);

            // 天数一律按天去重：同一个自然日在同一个计数器里最多计一次。
            // normalDays 取「当天标签是正常」的天（标签由当天全部记录决定）；
            // lateDays / earlyLeaveDays 取「当天出现过迟到/早退」的天 ——
            // 同一天既迟到又早退时两个计数器都计，这与「迟到优先于早退」只管标签并不冲突
            if (STATUS_NORMAL.equals(day.getStatus())) {
                normalDays++;
            }
            if (aggregate.lateRecord()) {
                lateDays++;
            }
            if (aggregate.earlyLeaveRecord()) {
                earlyLeaveDays++;
            }
            if (Boolean.TRUE.equals(day.getAbsent())) {
                absentDays++;
            }
            // 分钟是累加口径：一天多条迟到记录要一起算进来，不去重
            totalLateMinutes += day.getLateMinutes() == null ? 0 : day.getLateMinutes();
            totalEarlyLeaveMinutes += day.getEarlyLeaveMinutes() == null ? 0 : day.getEarlyLeaveMinutes();
        }

        dto.setNormalDays(normalDays);
        dto.setLateDays(lateDays);
        dto.setEarlyLeaveDays(earlyLeaveDays);
        dto.setAbsentDays(absentDays);
        dto.setTotalLateMinutes(totalLateMinutes);
        dto.setTotalEarlyLeaveMinutes(totalEarlyLeaveMinutes);
        dto.setDays(days);
        return dto;
    }

    /**
     * 20261031-chenweihua 汇总某一天的考勤。
     *
     * <p>状态优先级：迟到 &gt; 早退 &gt; 其它异常 &gt; 正常。
     * 迟到优先于早退只决定「当天标签」这一个值，
     * 而迟到天数与早退天数是两个独立计数器 —— 同一天既迟到又早退时，两个天数都要计。</p>
     *
     * <p>当天的事实以打卡明细为准；这天根本没有打卡明细时（典型是缺卡日）才退回日汇总，
     * 这样「当天标签 / 当天分钟 / 天数计数器」三者永远说同一件事，
     * 不会出现「标签是正常却有 12 分钟迟到」这种自相矛盾的数据。</p>
     */
    private DayAggregate buildDayAggregate(String date, List<CheckInRecord> dayRecords,
                                           AttendanceDailySummary summary) {
        AttendanceDaySummaryDTO dto = new AttendanceDaySummaryDTO();
        dto.setCheckDate(date);

        boolean otherAbnormal = false;
        String checkInTime = null;
        String checkOutTime = null;
        int lateMinutes = 0;
        int earlyLeaveMinutes = 0;

        if (dayRecords != null) {
            for (CheckInRecord record : dayRecords) {
                String status = record.getStatus();
                if (STATUS_LATE.equals(status)) {
                    lateMinutes += record.getAbnormalMinutes() == null ? 0 : record.getAbnormalMinutes();
                } else if (STATUS_EARLY_LEAVE.equals(status)) {
                    earlyLeaveMinutes += record.getAbnormalMinutes() == null ? 0 : record.getAbnormalMinutes();
                } else if (!STATUS_NORMAL.equals(status)) {
                    // 状态不在「正常/迟到/早退」之列（如缺勤）也按异常算，不能顶着「正常」出门
                    otherAbnormal = true;
                }

                String checkInType = record.getCheckInType();
                if (CHECK_IN_TYPE_ON_WORK.equals(checkInType)) {
                    checkInTime = record.getCheckInTime();
                } else if (CHECK_IN_TYPE_OFF_WORK.equals(checkInType)) {
                    checkOutTime = record.getCheckInTime();
                } else if (checkInTime == null) {
                    // 历史数据缺打卡类型：先到先得，至少别把上班/下班时间弄反
                    checkInTime = record.getCheckInTime();
                } else if (checkOutTime == null) {
                    checkOutTime = record.getCheckInTime();
                }
            }
        }

        boolean hasRecords = dayRecords != null && !dayRecords.isEmpty();
        boolean late;
        boolean earlyLeave;
        Integer dayLateMinutes;
        Integer dayEarlyLeaveMinutes;
        if (hasRecords) {
            // 有打卡明细：当天有没有迟到/早退、有多少分钟，都以明细为准
            late = hasRecordStatus(dayRecords, STATUS_LATE);
            earlyLeave = hasRecordStatus(dayRecords, STATUS_EARLY_LEAVE);
            dayLateMinutes = late ? Integer.valueOf(lateMinutes) : Integer.valueOf(0);
            dayEarlyLeaveMinutes = earlyLeave ? Integer.valueOf(earlyLeaveMinutes) : Integer.valueOf(0);
        } else {
            // 没有打卡明细（只可能在日汇总里有行）：以日汇总的上下班状态与分钟数为准
            Integer summaryLate = summary == null ? null : summary.getLateMinutes();
            Integer summaryEarlyLeave = summary == null ? null : summary.getEarlyLeaveMinutes();
            late = summary != null && (STATUS_LATE.equals(summary.getCheckInStatus())
                    || STATUS_LATE.equals(summary.getCheckOutStatus())
                    || (summaryLate != null && summaryLate > 0));
            earlyLeave = summary != null && (STATUS_EARLY_LEAVE.equals(summary.getCheckInStatus())
                    || STATUS_EARLY_LEAVE.equals(summary.getCheckOutStatus())
                    || (summaryEarlyLeave != null && summaryEarlyLeave > 0));
            dayLateMinutes = summaryLate;
            dayEarlyLeaveMinutes = summaryEarlyLeave;
        }

        // 缺卡只有日汇总能证明：打卡明细里根本没有「这天缺卡」这种记录。
        // 取不到就留 null —— 没有缺卡事实不等于「没缺卡」，填 false 是编事实
        Boolean absent = null;
        if (summary != null && summary.getAbsent() != null) {
            absent = "1".equals(summary.getAbsent());
        }

        String status;
        if (Boolean.TRUE.equals(absent)) {
            // 缺卡日以日汇总为准：整天判为异常
            status = STATUS_ABNORMAL;
        } else if (late) {
            status = STATUS_LATE;
        } else if (earlyLeave) {
            status = STATUS_EARLY_LEAVE;
        } else if (otherAbnormal) {
            status = STATUS_ABNORMAL;
        } else {
            status = STATUS_NORMAL;
        }

        dto.setStatus(status);
        dto.setCheckInTime(checkInTime != null ? checkInTime : (summary == null ? null : summary.getCheckInTime()));
        dto.setCheckOutTime(checkOutTime != null ? checkOutTime : (summary == null ? null : summary.getCheckOutTime()));
        dto.setLateMinutes(dayLateMinutes);
        dto.setEarlyLeaveMinutes(dayEarlyLeaveMinutes);
        dto.setAbsent(absent);
        return new DayAggregate(dto, late, earlyLeave);
    }

    /**
     * 20261031-chenweihua 当天的打卡明细里有没有指定状态的记录。
     *
     * <p>为什么不能只看分钟数：迟到记录也可能写了 0 分钟（迟到在允许分钟内），
     * 只看分钟数会把这种「迟到了但不算分钟」的记录漏掉，当天标签就错了。</p>
     */
    private boolean hasRecordStatus(List<CheckInRecord> dayRecords, String status) {
        for (CheckInRecord record : dayRecords) {
            if (status.equals(record.getStatus())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 20261031-chenweihua 一天的聚合结果。
     *
     * <p>把「当天标签」与「当天是否出现过迟到/早退」分开：
     * 迟到优先于早退只决定标签，迟到天数与早退天数是两个独立计数器，
     * 同一天既迟到又早退时两个计数都要加。</p>
     */
    private record DayAggregate(AttendanceDaySummaryDTO dto, boolean lateRecord, boolean earlyLeaveRecord) {
    }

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