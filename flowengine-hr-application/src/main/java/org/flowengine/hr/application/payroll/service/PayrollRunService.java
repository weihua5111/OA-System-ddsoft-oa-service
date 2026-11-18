package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrPayrollPayCmd;
import org.flowengine.hr.application.payroll.cmd.HrPayrollRunCreateCmd;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.application.payroll.vo.PayrollBankExportVo;
import org.flowengine.hr.application.payroll.vo.PayrollRunResultVo;

import java.util.List;

/**
 * 薪酬核算联动服务接口（B2-T5 业务核心，前端 payroll-effects.ts 后端单事务承接）。
 * 20261117-chenweihua：run+明细复合事务留后端（前端不双写派生数据，refreshMonthly 先例）；
 * 状态机 draft→calculated→approved（审批预留）→paid→archived；核算生效写 changeLog
 * （薪资金段 HrMasks.salary 掩码，台账对 deptManager 可见明文不得入留痕）。
 * 权限码复核在 Controller（hr:pay:run / hr:pay:payslip / hr:pay:export）；
 * 签收本人或 PAY_VIEW 代签、本人工资条的 userId 强制在本服务裁决（TC-SEC-01 服务端最终裁决）。
 */
public interface PayrollRunService {

    /**
     * 新建核算单（createRun L266）：draft 单+范围内在职员工逐人明细骨架；
     * draftId 幂等短路（失败重试复用同 id）；同月同 scope（集合等价）拒绝重复建单（TC-PAY-09）；
     * 同月非 draft run scope 交集非空拒（R1 交叉重复计薪门），不相交拆单放行。
     *
     * @return 核算单 id
     */
    Long createRun(HrPayrollRunCreateCmd cmd);

    /**
     * 一键核算（runPayroll L311）：draft/calculated→calculated 全链路——定薪当前版（月末口径）→
     * 薪资项快照→锁定月报加班费→奖惩→社保钳位→专项附加→累计预扣（历史 paid/archived prepaid）→
     * 逐人明细原位替换+taxProcess 七字段留痕。block 异常整批拒绝（ok=false 携带 issues）；
     * paid/archived 终态与 approved 预留态拒绝重算。
     */
    PayrollRunResultVo runPayroll(Long runId);

    /** 审定（approveRun L450，审批流预留）：calculated→approved；已 approved 幂等短路；非法跳转拒 */
    void approveRun(Long runId);

    /** 归档（archiveRun L453）：paid→archived；已 archived 幂等短路；非法跳转拒 */
    void archiveRun(Long runId);

    /** 发放登记（payRun L457）：calculated/approved→paid（paidTime+voucher）；已 paid 幂等短路；draft/archived 拒 */
    void payRun(Long runId, HrPayrollPayCmd cmd);

    /**
     * 工资条签收（payslip.vue signReceipt）：本人 OR 持 PAY_VIEW 的 HR 代签（B4-T2，canSign 口径；
     * 非本人且无代签权拒，未登录一律拒）；所属 run 为 draft 拒签（R1，0 元骨架非工资条）；
     * receipt=true+receiptTime；已签收幂等短路；留痕只含状态与时刻不含金额，代签 field=代签 区分。
     */
    void signReceipt(Long detailId);

    /**
     * 本人工资条查询（month yyyy-MM 可选，B4-T2：空白=全部月份，照前端 mySlips 列全月）：
     * 登录人 userId 强制，未登录返回空列表不泄露任何明细；draft run 明细排除（R1）。
     */
    List<HrPayrollDetailVo> myPayslips(String month);

    /**
     * 银行代发导出（bank-export.vue onExport）：仅 paid run 可导出；整批 rows+total（TC-PAY-11 合计断言）；
     * 缺档案/空卡号 warnings 不阻断；导出留痕合计掩码入台账。
     */
    PayrollBankExportVo bankExport(Long runId);
}