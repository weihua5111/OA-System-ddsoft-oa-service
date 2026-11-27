package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrEmployeeProfileCmd;
import org.flowengine.hr.application.core.query.HrEmployeeQuery;
import org.flowengine.hr.application.core.service.EmployeeProjectionService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工接口（B0 核心域资源 employee，花名册/档案，sys_user 只读投影）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:profile:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 *
 * <p>建账号/删账号属入职生效（T6）与系统管理域，B0 不提供 create/delete；
 * export/import T4 无对应方法，按需求说明「若 T4 无对应方法则不建端点」不建。
 */
@Slf4j
@RestController("hrEmployeeController")
@RequestMapping("/hr/employee")
@RequiredArgsConstructor
public class HrEmployeeController {

    private final EmployeeProjectionService employeeProjectionService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrEmployeeView> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              HrEmployeeQuery query) {
        PageResult<HrEmployeeView> result = employeeProjectionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrEmployeeView> detail(@PathVariable String id) {
        return R.ok(employeeProjectionService.detail(HrIds.parse(id)));
    }

    /** 修改基本资料（转发 updateUserProfile，先读后合并；逐字段变更留痕由应用服务负责） */
    @SaCheckPermission("hr:core:profile:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrEmployeeProfileCmd cmd) {
        employeeProjectionService.updateProfile(cmd);
        return R.ok();
    }

    /** 账号状态变更（0 正常 / 1 停用；照既有 PUT /{id}/status + @RequestParam 形态） */
    @SaCheckPermission("hr:core:profile:edit")
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable String id, @RequestParam String status) {
        employeeProjectionService.updateStatus(HrIds.parse(id), status);
        return R.ok();
    }
}
