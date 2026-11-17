package org.flowengine.hr.api.payroll;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.payroll.query.HrPayrollRunQuery;
import org.flowengine.hr.application.payroll.service.HrPayrollRunApplicationService;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 薪酬核算单接口（B2 薪酬福利域资源 payrollRun，本任务只读）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:pay:* 5 码 + hr:payroll:salary:view，
 * T1 登记 menu_id 12430-12435）：读 hr:pay:view。
 * 映射表写侧 create/update/delete→hr:pay:run（状态门服务层）与 run/approve/archive/pay 动作端点均归 T5：
 * T3 服务仅 page/detail（写经 T5 核算服务——FR-PAY-06 同月同 scope 幂等 + 状态机原子写），
 * 照简报「无写方法资源不建写端点」本任务不建，hr:pay:run 码留待 T5 消费。
 * 出参 HrPayrollRunVo：T3 已显式回填 createBy/createTime（T2 §7.1 移交核实闭环，无需再补映射）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPayrollRunController")
@RequestMapping("/hr/payrollRun")
@RequiredArgsConstructor
public class HrPayrollRunController {

    private final HrPayrollRunApplicationService payrollRunService;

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
}
