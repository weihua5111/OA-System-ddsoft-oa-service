package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.cmd.HrPayrollPayCmd;
import org.flowengine.hr.application.payroll.cmd.HrPayrollRunCreateCmd;
import org.flowengine.hr.application.payroll.query.HrPayrollRunQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollRunApplicationService;
import org.flowengine.hr.application.payroll.service.PayrollRunService;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.application.payroll.vo.PayrollBankExportVo;
import org.flowengine.hr.application.payroll.vo.PayrollRunResultVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 薪酬核算单接口（B2 薪酬福利域资源 payrollRun）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:pay:view。
 * B2-T5 补动作端点：create/run/approve/archive/pay 均挂 hr:pay:run（核算/发放同码，前端 guard R31 口径），
 * 状态门/幂等/本人强制在服务层（PayrollRunService）；银行导出挂 hr:pay:export（银行文件含明文，独立码）。
 * 通用 update/delete 不建端点（写经核算专用端点原子写，FR-PAY-06 同月同 scope 幂等+状态机）。
 * 出参 HrPayrollRunVo：T3 已显式回填 createBy/createTime；runPayroll 出参 PayrollRunResultVo
 * （ok=false 携带 issues 分级清单，HTTP 仍 200——ServiceException 外壳装不下 issues 数组）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPayrollRunController")
@RequestMapping("/hr/payrollRun")
@RequiredArgsConstructor
public class HrPayrollRunController {

    private final HrPayrollRunApplicationService payrollRunService;
    private final PayrollRunService payrollRunCalcService;

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/list")
    public TableDataInfo<HrPayrollRunVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              HrPayrollRunQuery query) {
        PageResult<HrPayrollRunVo> result = payrollRunService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:pay:view")
    @GetMapping("/{id}")
    public R<HrPayrollRunVo> detail(@PathVariable String id) {
        return R.ok(payrollRunService.detail(HrIds.parse(id)));
    }

    /** 新建核算单（draft 单+逐人明细骨架；draftId 幂等/同月同 scope 拒在服务层；id 字符串出参照既有 create） */
    @SaCheckPermission("hr:pay:run")
    @PostMapping
    public R<String> create(@RequestBody HrPayrollRunCreateCmd cmd) {
        return R.ok("操作成功", String.valueOf(payrollRunCalcService.createRun(cmd)));
    }

    /** 一键核算（draft/calculated→calculated 全链路，block 整批拒绝携带 issues） */
    @SaCheckPermission("hr:pay:run")
    @PostMapping("/{id}/run")
    public R<PayrollRunResultVo> run(@PathVariable String id) {
        return R.ok(payrollRunCalcService.runPayroll(HrIds.parse(id)));
    }

    /** 审定（calculated→approved，审批流预留；Flowable 挂点见服务实现类头） */
    @SaCheckPermission("hr:pay:run")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable String id) {
        payrollRunCalcService.approveRun(HrIds.parse(id));
        return R.ok();
    }

    /** 归档（paid→archived） */
    @SaCheckPermission("hr:pay:run")
    @PostMapping("/{id}/archive")
    public R<Void> archive(@PathVariable String id) {
        payrollRunCalcService.archiveRun(HrIds.parse(id));
        return R.ok();
    }

    /** 发放登记（calculated/approved→paid，paidTime+voucher 凭证） */
    @SaCheckPermission("hr:pay:run")
    @PostMapping("/{id}/pay")
    public R<Void> pay(@PathVariable String id, @RequestBody(required = false) HrPayrollPayCmd cmd) {
        payrollRunCalcService.payRun(HrIds.parse(id), cmd);
        return R.ok();
    }

    /** 银行代发导出（仅 paid run；整批明文 rows+total，导出留痕合计掩码在服务层） */
    @SaCheckPermission("hr:pay:export")
    @GetMapping("/{id}/bank-export")
    public R<PayrollBankExportVo> bankExport(@PathVariable String id) {
        return R.ok(payrollRunCalcService.bankExport(HrIds.parse(id)));
    }
}
