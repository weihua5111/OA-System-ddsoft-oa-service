package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.query.HrAttendanceMonthlyQuery;
import org.flowengine.hr.application.attendance.service.AttendanceAggregateService;
import org.flowengine.hr.application.attendance.service.HrAttendanceMonthlyApplicationService;
import org.flowengine.hr.application.attendance.service.MonthlyLockService;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考勤月报接口（B1 考勤假期域资源 attendanceMonthly，派生投影，P2 薪酬输入）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view；无通用写端点（refresh/lock/unlock 动作端点 T5 已建：refresh→hr:att:edit、
 * lock/unlock→hr:att:lock，前端 refreshMonthly/lockMonthly R31 同码；locked/lockedBy/lockedTime
 * 由 MonthlyLockService 维护，T3 无写方法不建）。
 *
 * <p>B2 挂点（薪酬核算数据）：locked=true 月报是 P2 薪酬核算的冻结输入（出勤/请假/加班计数），
 * 薪酬模块接入时只消费锁定行；解锁重算后须重新核算。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrAttendanceMonthlyController")
@RequestMapping("/hr/attendanceMonthly")
@RequiredArgsConstructor
public class HrAttendanceMonthlyController {

    private final HrAttendanceMonthlyApplicationService attendanceMonthlyService;
    private final AttendanceAggregateService aggregateService;
    private final MonthlyLockService monthlyLockService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrAttendanceMonthly> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   HrAttendanceMonthlyQuery query) {
        PageResult<HrAttendanceMonthly> result = attendanceMonthlyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrAttendanceMonthly> detail(@PathVariable String id) {
        return R.ok(attendanceMonthlyService.detail(HrIds.parse(id)));
    }

    /** 月报刷新（20261117-chenweihua T5）：daily 聚合→monthly upsert，锁定行跳过，overtimeHours 单据回填 */
    @SaCheckPermission("hr:att:edit")
    @PostMapping("/refresh")
    public R<Void> refresh(@RequestParam String month) {
        return R.ok(aggregateService.refreshMonthly(month));
    }

    /** 锁定月报（T5，TC-ATT-10）：幂等；锁定后该月重算/刷新/单据生效一律拒绝 */
    @SaCheckPermission("hr:att:lock")
    @PostMapping("/{id}/lock")
    public R<Void> lock(@PathVariable String id) {
        monthlyLockService.lock(HrIds.parse(id));
        return R.ok();
    }

    /** 解锁月报（T5）：幂等；解锁后刷新可重算该月报 */
    @SaCheckPermission("hr:att:lock")
    @PostMapping("/{id}/unlock")
    public R<Void> unlock(@PathVariable String id) {
        monthlyLockService.unlock(HrIds.parse(id));
        return R.ok();
    }
}
