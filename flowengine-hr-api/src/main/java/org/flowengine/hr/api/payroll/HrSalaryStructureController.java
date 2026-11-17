package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrSalaryStructureCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryStructureQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryStructureApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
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
 * 薪资结构接口（B2 薪酬福利域资源 salaryStructure）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:pay:view；写 hr:pay:edit。
 * 结构本身非薪资金额数据，读不挂 SALARY_VIEW（R49 门控边界只覆盖薪资派生资源）。
 * 通用 CRUD 无副作用（B1 裁决红线）：结构留痕由调用方成对写或 T5 专用端点原子写。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrSalaryStructureController")
@RequestMapping("/hr/salaryStructure")
@RequiredArgsConstructor
public class HrSalaryStructureController {

    private final HrSalaryStructureApplicationService salaryStructureService;

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/list")
    public TableDataInfo<HrSalaryStructure> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrSalaryStructureQuery query) {
        PageResult<HrSalaryStructure> result = salaryStructureService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/{id}")
    public R<HrSalaryStructure> detail(@PathVariable String id) {
        return R.ok(salaryStructureService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrSalaryStructureCmd cmd) {
        return R.ok("操作成功", String.valueOf(salaryStructureService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrSalaryStructureCmd cmd) {
        salaryStructureService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        salaryStructureService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
