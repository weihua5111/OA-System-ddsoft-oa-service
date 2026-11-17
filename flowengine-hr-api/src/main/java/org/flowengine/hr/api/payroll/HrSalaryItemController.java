package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrSalaryItemCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryItemQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryItemApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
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
 * 薪资项接口（B2 薪酬福利域资源 salaryItem）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:pay:view；写 hr:pay:edit。
 * 薪资项为结构配置模板非员工薪资数据，读不挂 SALARY_VIEW（R49 门控边界只覆盖薪资派生资源）。
 * listByStructureId 为结构详情/核算流水线内部消费（T3 预留），照 B0/B1 口径不另开读端点。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrSalaryItemController")
@RequestMapping("/hr/salaryItem")
@RequiredArgsConstructor
public class HrSalaryItemController {

    private final HrSalaryItemApplicationService salaryItemService;

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/list")
    public TableDataInfo<HrSalaryItem> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            HrSalaryItemQuery query) {
        PageResult<HrSalaryItem> result = salaryItemService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/{id}")
    public R<HrSalaryItem> detail(@PathVariable String id) {
        return R.ok(salaryItemService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrSalaryItemCmd cmd) {
        return R.ok("操作成功", String.valueOf(salaryItemService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrSalaryItemCmd cmd) {
        salaryItemService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        salaryItemService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
