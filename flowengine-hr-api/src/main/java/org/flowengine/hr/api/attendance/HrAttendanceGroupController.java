package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.cmd.HrAttendanceGroupCmd;
import org.flowengine.hr.application.attendance.query.HrAttendanceGroupQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceGroupApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 考勤组接口（B1 考勤假期域资源 attendanceGroup）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view，写 hr:att:edit（create/update/delete）；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrAttendanceGroupController")
@RequestMapping("/hr/attendanceGroup")
@RequiredArgsConstructor
public class HrAttendanceGroupController {

    private final HrAttendanceGroupApplicationService attendanceGroupService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrAttendanceGroup> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrAttendanceGroupQuery query) {
        PageResult<HrAttendanceGroup> result = attendanceGroupService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrAttendanceGroup> detail(@PathVariable String id) {
        return R.ok(attendanceGroupService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:att:edit")
    @PostMapping
    public R<String> create(@RequestBody HrAttendanceGroupCmd cmd) {
        return R.ok("操作成功", String.valueOf(attendanceGroupService.create(cmd)));
    }

    @SaCheckPermission("hr:att:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrAttendanceGroupCmd cmd) {
        attendanceGroupService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:att:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        attendanceGroupService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
