package org.flowengine.crm.attendance.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.attendance.dto.AttendanceStatisticsResponseDTO;
import org.flowengine.crm.attendance.dto.AttendanceUserSummaryDTO;
import org.flowengine.crm.attendance.dto.CheckInRecordResponseDTO;
import org.flowengine.crm.attendance.dto.OutsideCheckInRecordResponseDTO;
import org.flowengine.crm.attendance.service.AttendanceApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * CRM 考勤读取接口。
 *
 * <p>20261117：宿主考勤模块下架，CRM「考勤日历 / 考勤统计 / 移动签到 / 员工绩效」
 * 四个页面仍需要的 4 个读端点迁入 CRM，对外 URL 与返回结构完全保持不变。
 * 写接口（打卡 / 地点 / 组 / 规则）已随宿主考勤模块一并删除。</p>
 */
@Slf4j
@RestController("crmAttendanceReadController")
@RequiredArgsConstructor
@Tag(name = "CRM考勤读取", description = "CRM 页面使用的考勤只读接口")
@SaCheckLogin
public class CrmAttendanceReadController {

    private final AttendanceApplicationService attendanceService;

    @GetMapping("/attendance/monthRecords")
    @Operation(summary = "获取月度打卡记录", description = "获取当前用户指定月份的打卡记录")
    public R<List<CheckInRecordResponseDTO>> getMonthRecords(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            return R.ok(attendanceService.getMonthCheckInRecords(userId, startDate, endDate));
        } catch (Exception e) {
            log.error("获取月度打卡记录失败", e);
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/attendance/outsideRecords")
    @Operation(summary = "获取外勤打卡记录", description = "获取当前用户外勤打卡记录")
    public R<List<OutsideCheckInRecordResponseDTO>> getOutsideRecords(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam(required = false) String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            return R.ok(attendanceService.getOutsideCheckInRecords(userId, startDate, endDate));
        } catch (Exception e) {
            log.error("获取外勤打卡记录失败", e);
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/attendance/statistics")
    @Operation(summary = "获取考勤统计", description = "获取当前用户指定时间段的考勤统计")
    public R<AttendanceStatisticsResponseDTO> getStatistics(
            @Parameter(description = "开始日期(yyyy-MM-dd)") @RequestParam String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)") @RequestParam String endDate) {
        try {
            Long userId = LoginHelper.getUserId();
            return R.ok(attendanceService.getStatistics(userId, startDate, endDate));
        } catch (Exception e) {
            log.error("获取考勤统计失败", e);
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/attendance/admin/userSummaries")
    @Operation(summary = "获取全员考勤汇总", description = "按部门与日期区间查询全员每天的考勤状态及每人汇总")
    public R<List<AttendanceUserSummaryDTO>> getUserSummaries(
            @Parameter(description = "部门ID，为空查全部部门") @RequestParam(required = false) Long deptId,
            @Parameter(description = "用户ID，为空查全部人员") @RequestParam(required = false) Long userId,
            @Parameter(description = "开始日期(yyyy-MM-dd)，为空不限") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期(yyyy-MM-dd)，为空不限") @RequestParam(required = false) String endDate) {
        try {
            return R.ok(attendanceService.getUserSummaries(deptId, userId, startDate, endDate));
        } catch (Exception e) {
            log.error("获取全员考勤汇总失败", e);
            return R.fail(e.getMessage());
        }
    }
}
