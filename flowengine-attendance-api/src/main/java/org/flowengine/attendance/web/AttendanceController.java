package org.flowengine.attendance.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.attendance.application.dto.*;
import org.flowengine.attendance.application.service.AttendanceApplicationService;
import org.flowengine.attendance.domain.model.entity.AttendanceLocation;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 考勤打卡 Controller
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/attendance")
@Tag(name = "考勤打卡管理", description = "考勤打卡相关接口")
@Slf4j
public class AttendanceController {

    private final AttendanceApplicationService attendanceService;

    /**
     * 上班打卡
     */
    @PostMapping("/checkIn")
    @Operation(summary = "上班打卡", description = "用户进行上班打卡")
    public R<CheckInRecordResponseDTO> checkIn(
            @Valid @RequestBody CheckInRequestDTO request,
            HttpServletRequest httpRequest) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            String ipAddress = getClientIp(httpRequest);
            CheckInRecordResponseDTO result = attendanceService.checkIn(
                    request, userId, userName, null, null, ipAddress);
            return R.ok(result);
        } catch (Exception e) {
            log.error("上班打卡失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 下班打卡
     */
    @PostMapping("/checkOut")
    @Operation(summary = "下班打卡", description = "用户进行下班打卡")
    public R<Void> checkOut(
            @Valid @RequestBody CheckInRequestDTO request,
            HttpServletRequest httpRequest) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            String ipAddress = getClientIp(httpRequest);
            attendanceService.checkOut(request, userId, userName, null, null, ipAddress);
            return R.ok();
        } catch (Exception e) {
            log.error("下班打卡失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 外勤打卡
     */
    @PostMapping("/outsideCheckIn")
    @Operation(summary = "外勤打卡", description = "用户进行外勤打卡")
    public R<OutsideCheckInRecordResponseDTO> outsideCheckIn(
            @Valid @RequestBody OutsideCheckInRequestDTO request) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            OutsideCheckInRecordResponseDTO result = attendanceService.outsideCheckIn(
                    request, userId, userName, null, null);
            return R.ok(result);
        } catch (Exception e) {
            log.error("外勤打卡失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取用户当天打卡记录
     */
    @GetMapping("/todayRecords")
    @Operation(summary = "获取当天打卡记录", description = "获取当前用户当天所有打卡记录")
    public R<List<CheckInRecordResponseDTO>> getTodayRecords() {
        try {
            Long userId = LoginHelper.getUserId();
            var records = attendanceService.getTodayCheckInRecords(userId);
            return R.ok(records);
        } catch (Exception e) {
            log.error("获取打卡记录失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取用户月度打卡记录
     */
    @GetMapping("/monthRecords")
    @Operation(summary = "获取月度打卡记录", description = "获取当前用户指定月份的打卡记录")
    public R<List<CheckInRecordResponseDTO>> getMonthRecords(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            var records = attendanceService.getMonthCheckInRecords(userId, startDate, endDate);
            return R.ok(records);
        } catch (Exception e) {
            log.error("获取月度打卡记录失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取用户外勤打卡记录
     */
    @GetMapping("/outsideRecords")
    @Operation(summary = "获取外勤打卡记录", description = "获取当前用户外勤打卡记录")
    public R<List<OutsideCheckInRecordResponseDTO>> getOutsideRecords(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam(required = false) String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            var records = attendanceService.getOutsideCheckInRecords(userId, startDate, endDate);
            return R.ok(records);
        } catch (Exception e) {
            log.error("获取外勤打卡记录失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取考勤统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取考勤统计", description = "获取当前用户指定时间段的考勤统计")
    public R<AttendanceStatisticsResponseDTO> getStatistics(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            var statistics = attendanceService.getStatistics(userId, startDate, endDate);
            return R.ok(statistics);
        } catch (Exception e) {
            log.error("获取考勤统计失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取用户考勤地点
     */
    @GetMapping("/userLocation")
    @Operation(summary = "获取用户考勤地点", description = "获取当前用户关联的考勤地点")
    public R<AttendanceLocation> getUserLocation() {
        try {
            Long userId = LoginHelper.getUserId();
            AttendanceLocation location = attendanceService.getUserLocation(userId);
            return R.ok(location);
        } catch (Exception e) {
            log.error("获取用户考勤地点失败", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 获取客户端IP地址
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}