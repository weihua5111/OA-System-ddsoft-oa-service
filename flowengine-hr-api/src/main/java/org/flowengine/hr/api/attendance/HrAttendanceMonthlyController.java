package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.query.HrAttendanceMonthlyQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceMonthlyApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考勤月报接口（B1 考勤假期域资源 attendanceMonthly，只读派生投影，P2 薪酬输入）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view；无写端点（refresh/lock/unlock 动作端点 T5 建，hr:att:lock 届时启用；
 * locked/lockedBy/lockedTime 由 T5 锁定服务维护，T3 无写方法不建）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrAttendanceMonthlyController")
@RequestMapping("/hr/attendanceMonthly")
@RequiredArgsConstructor
public class HrAttendanceMonthlyController {

    private final HrAttendanceMonthlyApplicationService attendanceMonthlyService;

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
}