package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.query.HrPayrollDetailQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollDetailApplicationService;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 薪酬核算明细接口（B2 薪酬福利域资源 payrollDetail，只读）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（薪资资源读挂 SALARY_VIEW 是 R49 门控边界）。
 * 无写端点——明细由 T5 核算生成（逐人产出/重算原位替换/签收登记均归 T5 专用端点）；
 * payslip 本人端点（hr:pay:payslip + listByUserMonth 本人强制越权防护）归 T5，本任务不建。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPayrollDetailController")
@RequestMapping("/hr/payrollDetail")
@RequiredArgsConstructor
public class HrPayrollDetailController {

    private final HrPayrollDetailApplicationService payrollDetailService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrPayrollDetailVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrPayrollDetailQuery query) {
        PageResult<HrPayrollDetailVo> result = payrollDetailService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrPayrollDetailVo> detail(@PathVariable String id) {
        return R.ok(payrollDetailService.detail(HrIds.parse(id)));
    }
}
