package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileVersionQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryProfileVersionApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 定薪版本接口（B2 薪酬福利域资源 salaryProfileVersion，只读）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（薪资资源读挂 SALARY_VIEW 是 R49 门控边界）；
 * 无写端点——版本链由 salaryProfile 定薪/调薪变更服务层生成（T3 appendVersion），不可独立增删改。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrSalaryProfileVersionController")
@RequestMapping("/hr/salaryProfileVersion")
@RequiredArgsConstructor
public class HrSalaryProfileVersionController {

    private final HrSalaryProfileVersionApplicationService salaryProfileVersionService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrSalaryProfileVersion> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      HrSalaryProfileVersionQuery query) {
        PageResult<HrSalaryProfileVersion> result = salaryProfileVersionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrSalaryProfileVersion> detail(@PathVariable String id) {
        return R.ok(salaryProfileVersionService.detail(HrIds.parse(id)));
    }
}
