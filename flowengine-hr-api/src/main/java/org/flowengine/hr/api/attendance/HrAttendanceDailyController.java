package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.query.HrAttendanceDailyQuery;
import org.flowengine.hr.application.attendance.service.AttendanceAggregateService;
import org.flowengine.hr.application.attendance.service.HrAttendanceDailyApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * 考勤日汇总接口（B1 考勤假期域资源 attendanceDaily，派生投影）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view；无通用写端点（日汇总写仅经聚合服务 recalc，杜绝与聚合双写冲突，T3 无写方法不建）；
 * recalc 动作端点 T5 已建→hr:att:edit（前端 recalcDaily 触发页 R31 同码），锁定月报拒绝重算。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrAttendanceDailyController")
@RequestMapping("/hr/attendanceDaily")
@RequiredArgsConstructor
public class HrAttendanceDailyController {

    private final HrAttendanceDailyApplicationService attendanceDailyService;
    private final AttendanceAggregateService aggregateService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrAttendanceDaily> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrAttendanceDailyQuery query) {
        PageResult<HrAttendanceDaily> result = attendanceDailyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrAttendanceDaily> detail(@PathVariable String id) {
        return R.ok(attendanceDailyService.detail(HrIds.parse(id)));
    }

    /**
     * 日汇总重算（20261117-chenweihua T5）：打卡+生效单据→judgePunch/leaveHours→upsert by (userId,workDate)。
     * 员工不存在/无班次返回 null data（前端静默跳过同口径）；该人该月月报锁定拒绝。
     */
    @SaCheckPermission("hr:att:edit")
    @PostMapping("/recalc")
    public R<HrAttendanceDaily> recalc(@RequestParam String userId, @RequestParam String date) {
        LocalDate workDate;
        try {
            workDate = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new ServiceException("日期须为 YYYY-MM-DD 格式");
        }
        return R.ok(aggregateService.recalcDaily(HrIds.parse(userId), workDate));
    }
}
