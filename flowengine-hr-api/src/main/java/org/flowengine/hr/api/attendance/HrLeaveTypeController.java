package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.cmd.HrLeaveTypeCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveTypeQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveTypeApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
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
 * 假期类型接口（B1 考勤假期域资源 leaveType）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view，写 hr:att:edit（create/update/delete）；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrLeaveTypeController")
@RequestMapping("/hr/leaveType")
@RequiredArgsConstructor
public class HrLeaveTypeController {

    private final HrLeaveTypeApplicationService leaveTypeService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrLeaveType> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrLeaveTypeQuery query) {
        PageResult<HrLeaveType> result = leaveTypeService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrLeaveType> detail(@PathVariable String id) {
        return R.ok(leaveTypeService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:att:edit")
    @PostMapping
    public R<String> create(@RequestBody HrLeaveTypeCmd cmd) {
        return R.ok("操作成功", String.valueOf(leaveTypeService.create(cmd)));
    }

    @SaCheckPermission("hr:att:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrLeaveTypeCmd cmd) {
        leaveTypeService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:att:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        leaveTypeService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
