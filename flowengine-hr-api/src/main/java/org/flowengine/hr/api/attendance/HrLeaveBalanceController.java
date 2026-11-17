package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.cmd.HrLeaveBalanceCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveBalanceQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveBalanceApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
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
 * 假期余额接口（B1 考勤假期域资源 leaveBalance）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:balance；调整→hr:att:edit（create/update/delete 均属余额调整写路径，逐字段差额留痕
 * 由应用服务 append leaveBalanceLog，T3）；freeze/unfreeze 写路径 T5 建，本任务不建。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrLeaveBalanceController")
@RequestMapping("/hr/leaveBalance")
@RequiredArgsConstructor
public class HrLeaveBalanceController {

    private final HrLeaveBalanceApplicationService leaveBalanceService;

    @SaCheckPermission("hr:att:balance")
    @GetMapping("/list")
    public TableDataInfo<HrLeaveBalance> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              HrLeaveBalanceQuery query) {
        PageResult<HrLeaveBalance> result = leaveBalanceService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:balance")
    @GetMapping("/{id}")
    public R<HrLeaveBalance> detail(@PathVariable String id) {
        return R.ok(leaveBalanceService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:att:edit")
    @PostMapping
    public R<String> create(@RequestBody HrLeaveBalanceCmd cmd) {
        return R.ok("操作成功", String.valueOf(leaveBalanceService.create(cmd)));
    }

    @SaCheckPermission("hr:att:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrLeaveBalanceCmd cmd) {
        leaveBalanceService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:att:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        leaveBalanceService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}