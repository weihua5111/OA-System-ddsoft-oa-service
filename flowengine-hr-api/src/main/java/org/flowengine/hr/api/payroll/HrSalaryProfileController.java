package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrSalaryProfileCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryProfileApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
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
 * 定薪档案接口（B2 薪酬福利域资源 salaryProfile）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（薪资资源读挂 SALARY_VIEW 是 R49 门控边界）；
 * 写 hr:pay:edit（create=定薪生首版，update=调薪生新版本，版本链服务层生成）。
 * detailByUserId 为 T5 核算流水线消费预留（T3），照 B0/B1 口径不另开读端点。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrSalaryProfileController")
@RequestMapping("/hr/salaryProfile")
@RequiredArgsConstructor
public class HrSalaryProfileController {

    private final HrSalaryProfileApplicationService salaryProfileService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrSalaryProfile> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               HrSalaryProfileQuery query) {
        PageResult<HrSalaryProfile> result = salaryProfileService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrSalaryProfile> detail(@PathVariable String id) {
        return R.ok(salaryProfileService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrSalaryProfileCmd cmd) {
        return R.ok("操作成功", String.valueOf(salaryProfileService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrSalaryProfileCmd cmd) {
        salaryProfileService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        salaryProfileService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
