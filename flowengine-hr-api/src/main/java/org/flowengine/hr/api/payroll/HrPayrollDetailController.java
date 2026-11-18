package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.query.HrPayrollDetailQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollDetailApplicationService;
import org.flowengine.hr.application.payroll.service.PayrollRunService;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 薪酬核算明细接口（B2 薪酬福利域资源 payrollDetail）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:payroll:salary:view（薪资资源读挂 SALARY_VIEW 是 R49 门控边界）。
 * 明细产出/重算原位替换归核算服务（无通用写端点）；B2-T5 补本人端点：
 * POST /{id}/receipt 签收 + GET /mine 本人工资条（B4-T2：receipt 入口 payslip/view 两码 OR，
 * 服务层本人或 PAY_VIEW 代签裁决；mine month 可选空=全月份——employee 无 SALARY_VIEW
 * 但自己的工资条必须能看，R49 本人例外；TC-SEC-01 服务端登录态最终裁决）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPayrollDetailController")
@RequestMapping("/hr/payrollDetail")
@RequiredArgsConstructor
public class HrPayrollDetailController {

    private final HrPayrollDetailApplicationService payrollDetailService;
    private final PayrollRunService payrollRunCalcService;

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/list")
    public TableDataInfo<HrPayrollDetailVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrPayrollDetailQuery query) {
        PageResult<HrPayrollDetailVo> result = payrollDetailService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 本人工资条（month yyyy-MM 可选，B4-T2：空=全部月份照前端 mySlips 列全月；登录人 userId 强制，未登录空列表；字面量路径优先于 /{id} 模式） */
    @SaCheckPermission("hr:pay:payslip")
    @GetMapping("/mine")
    public R<List<HrPayrollDetailVo>> mine(@RequestParam(required = false) String month) {
        return R.ok(payrollRunCalcService.myPayslips(month));
    }

    @SaCheckPermission("hr:payroll:salary:view")
    @GetMapping("/{id}")
    public R<HrPayrollDetailVo> detail(@PathVariable String id) {
        return R.ok(payrollDetailService.detail(HrIds.parse(id)));
    }

    /**
     * 工资条签收（B4-T2：本人 OR 持 hr:pay:view 的 HR 代签，照 payslip.vue canSign=PAY_VIEW||本人；
     * 入口两码 OR，本人/代签裁决+幂等短路在服务层；receipt=true+receiptTime，代签留痕区分，不含金额）
     */
    @SaCheckPermission(value = {"hr:pay:payslip", "hr:pay:view"}, mode = SaMode.OR)
    @PostMapping("/{id}/receipt")
    public R<Void> receipt(@PathVariable String id) {
        payrollRunCalcService.signReceipt(HrIds.parse(id));
        return R.ok();
    }
}
