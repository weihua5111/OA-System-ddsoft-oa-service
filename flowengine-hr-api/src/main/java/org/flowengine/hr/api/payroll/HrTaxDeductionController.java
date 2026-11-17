package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrTaxDeductionCmd;
import org.flowengine.hr.application.payroll.query.HrTaxDeductionQuery;
import org.flowengine.hr.application.payroll.service.HrTaxDeductionApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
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
 * 个税专项附加扣除接口（B2 薪酬福利域资源 taxDeduction）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（薪资资源读挂 SALARY_VIEW 是 R49 门控边界，
 * 映射表逐字；扣除额为政策定额非薪资派生，掩码口径不适用——T3 类注 T5 C1 裁决，门控仍按表挂码）；
 * 写 hr:pay:edit（审核 toggle 走 update，口径变更服务层重置 reviewed）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrTaxDeductionController")
@RequestMapping("/hr/taxDeduction")
@RequiredArgsConstructor
public class HrTaxDeductionController {

    private final HrTaxDeductionApplicationService taxDeductionService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrTaxDeduction> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              HrTaxDeductionQuery query) {
        PageResult<HrTaxDeduction> result = taxDeductionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrTaxDeduction> detail(@PathVariable String id) {
        return R.ok(taxDeductionService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PostMapping
    public R<String> create(@RequestBody HrTaxDeductionCmd cmd) {
        return R.ok("操作成功", String.valueOf(taxDeductionService.create(cmd)));
    }

    @SaCheckPermission("hr:pay:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrTaxDeductionCmd cmd) {
        taxDeductionService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:pay:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        taxDeductionService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
