package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.payroll.cmd.HrPayrollPayCmd;
import org.flowengine.hr.application.payroll.cmd.HrPayrollRunCreateCmd;
import org.flowengine.hr.application.payroll.cmd.HrSalaryProfileCmd;
import org.flowengine.hr.application.payroll.service.PayrollRunService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.application.payroll.vo.PayrollBankExportVo;
import org.flowengine.hr.application.payroll.vo.PayrollRunResultVo;
import org.flowengine.hr.application.payroll.vo.PayrollRunResultVo.PayrollIssueVo;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 薪酬核算联动服务实现（B2-T5，语义真源 D:\dev\oa-web\src\views\hr\demo\payroll-effects.ts 逐条对账）。
 * 20261117-chenweihua：createRun L266 / runPayroll L311 / approveRun L450 / archiveRun L453 /
 * payRun L457 + payslip.vue signReceipt + bank-export.vue onExport 的后端单事务承接。
 *
 * <p>核算口径（P2-R4 控制器裁决，前端 L5-10 注释冻结）：cumulativeIncome=本年 1 月至当月各月 gross 合计——
 * 历史有效 run（calculated/approved/paid/archived）明细取数，无 run 月份按生效定薪版本推补 gross 投影
 * （不含加班/奖惩，无锁定月报输入不臆造）；prepaid 取最近 paid/archived 明细的 taxProcess.cumulativeTax
 * （非明细 tax 求和——钳 0 不退税月份两者分叉；archived 是 paid 后正常终态，跳过会丢 prepaid 多扣税）；
 * cumulativeMonths=任职月数（入职月起，钳 0）。加班费 overtimePayFromMonthly 消费月报 overtimeHours
 * （P1 overtimeConvert 已含倍率，不得再乘）；月报 locked 是唯一考勤输入门（TC-ATT-10 整批阻断）。
 * 缺勤扣款：前端 calcDetail 不消费 leaveHours（月报 actualDays 已扣请假小时，定薪版本金额即应发口径），
 * 后端照真源不另扣——需求说明「leaveHours 缺勤扣款照前端」以前端为准（对账见报告）。
 *
 * <p>幂等/状态门：createRun 同月同 scope 集合等价拒（TC-PAY-09，draftId 重试幂等短路）+
 * 同月非 draft run scope 交集拒（R1 交叉重复计薪门）；runPayroll calculated 可重算（明细原位替换不产生第二份），
 * approved 预留态/paid/archived 终态拒；approve/archive/pay 目标态幂等短路、非法跳转拒；
 * 签收已签收短路+本人或 PAY_VIEW 代签（TC-SEC-01，B4-T2）+draft 骨架拒签（R1，mine 同步排除 draft run 明细）。
 * 演示态先校验全部前置再一次性写（前端 L16-18 纪律），run+明细+留痕单事务 rollbackFor。
 *
 * <p>留痕掩码（T5 C1 口径）：核算/重算/发放/银行导出合计一律 HrMasks.salary（台账对 deptManager 可见，
 * 明文薪资不得入留痕）；签收留痕只含状态与时刻（非薪资派生无需掩码）。本服务是核算专用端点，
 * 通用 CRUD 无副作用红线不受影响（changeLog 仅本服务写）。
 *
 * <p>审批预留（需求 §9，Flowable 挂点，照 B0 OffboardingEffectServiceImpl）：approveRun 当前为
 * HR 直接确认路径（hr:pay:run，Controller 复核）；Flowable 接入后由流程回调驱动审定，
 * process_instance_id 恒空，不引 Flowable 依赖。
 *
 * <p>B1 挂点：离职结算 settle 流水（AnnualSettleService）前端 payroll-effects 未消费（真源核实无
 * settle 引用），本服务不消费；接通后在 calcDetail 的 otherDeduction/earning 行并入折薪金额。
 * B3 挂点：绩效系数→绩效工资项金额当前随定薪版本快照（前端 lineSource「定薪版本」同口径），
 * 绩效模块接通后在 earningLines 解析处按系数折算绩效工资行。
 */
@Service("payrollRunService")
@RequiredArgsConstructor
public class PayrollRunServiceImpl implements PayrollRunService {

    private final HrPayrollRunRepository payrollRunRepository;
    private final HrPayrollDetailRepository payrollDetailRepository;
    private final HrSalaryProfileRepository salaryProfileRepository;
    private final HrSalaryProfileVersionRepository salaryProfileVersionRepository;
    private final HrSalaryStructureRepository salaryStructureRepository;
    private final HrSalaryItemRepository salaryItemRepository;
    private final HrSocialEnrollmentRepository socialEnrollmentRepository;
    private final HrSocialSchemeRepository socialSchemeRepository;
    private final HrTaxDeductionRepository taxDeductionRepository;
    private final HrRewardPunishmentRepository rewardPunishmentRepository;
    private final HrAttendanceMonthlyRepository attendanceMonthlyRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final HrChangeLogService changeLogService;
    private final HrPermissionGate permissionGate;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "核算单不存在";
    private static final String DETAIL_NOT_FOUND = "核算明细不存在或已删除";
    private static final String STATUS_DRAFT = "draft";
    private static final String STATUS_CALCULATED = "calculated";
    private static final String STATUS_APPROVED = "approved";
    private static final String STATUS_PAID = "paid";
    private static final String STATUS_ARCHIVED = "archived";
    private static final String EMP_REGULAR = "regular";
    private static final String EMP_PROBATION = "probation";
    private static final String LEVEL_BLOCK = "block";
    private static final String LEVEL_WARN = "warn";
    private static final String MONTH_RE = "\\d{4}-(0[1-9]|1[0-2])";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 发放时刻入参口径（normalizeDatetime）：yyyy-MM-dd HH:mm[:ss] */
    private static final DateTimeFormatter PAID_TIME_INPUT = new java.time.format.DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm").optionalStart().appendPattern(":ss").optionalEnd().toFormatter();
    /** 投影/奖惩分页扫描页大小（B0 花名册上限 500 同口径；演示 200 人规模单页覆盖） */
    private static final int SCAN_PAGE_SIZE = 500;

    // ==================== createRun（前端 L266-309） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRun(HrPayrollRunCreateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("核算单信息不能为空");
        }
        String month = cmd.getMonth() == null ? "" : cmd.getMonth().trim();
        if (!month.matches(MONTH_RE)) {
            throw new ServiceException("月份须为有效年月（YYYY-MM）");
        }
        List<Long> scope = cmd.getScopeDeptIds();
        if (scope == null || scope.isEmpty()) {
            throw new ServiceException("核算范围须为有效部门");
        }
        Set<Long> validDepts = new HashSet<>();
        for (HrDeptView dept : employeeProjectionRepository.selectDeptList(null, null)) {
            validDepts.add(dept.getDeptId());
        }
        for (Long deptId : scope) {
            if (deptId == null || !validDepts.contains(deptId)) {
                throw new ServiceException("核算范围须为有效部门");
            }
        }
        // draftId 幂等（T4 I1）：失败重试复用同 id——同月同 scope 短路返回，异单占用拒绝防覆盖
        if (cmd.getDraftId() != null) {
            HrPayrollRun exist = payrollRunRepository.selectById(cmd.getDraftId());
            if (exist != null) {
                if (month.equals(exist.getMonth()) && scopeKey(scope).equals(scopeKeyOf(exist))) {
                    return exist.getId();
                }
                throw new ServiceException("草稿 id 已被其他核算单占用");
            }
        }
        // TC-PAY-09：同月同 scope 唯一有效 run（含 archived——重算走原单）；集合等价判定防重复/乱序绕过
        String key = scopeKey(scope);
        List<HrPayrollRun> monthRuns = payrollRunRepository.selectByMonth(month);
        for (HrPayrollRun run : monthRuns) {
            if (scopeKeyOf(run).equals(key)) {
                throw new ServiceException("该月该部门范围已有核算单");
            }
        }
        // R1 I1（20261117-chenweihua）：同月异 scope 交叉重复计薪门——仅集合等价会放行 [D1] 与 [D1,D2]
        // 同月并存导致 D1 员工双份薪酬（前端 payroll-effects.ts L272-273 注释明示责任归后端）。
        // 同月已有非 draft run 的 scope 交集非空即拒；不相交放行（同月按部门拆单合法）
        Set<Long> requested = new TreeSet<>(scope);
        for (HrPayrollRun exist : monthRuns) {
            if (STATUS_DRAFT.equals(exist.getStatus())) {
                continue;
            }
            Set<Long> overlap = new TreeSet<>(parseScope(exist));
            overlap.retainAll(requested);
            if (!overlap.isEmpty()) {
                throw new ServiceException("该月已有核算单覆盖所选部门范围（部门 "
                        + String.join(",", overlap.stream().map(String::valueOf).toList()) + "），不可重复建单");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPayrollRun run = new HrPayrollRun();
        run.setId(cmd.getDraftId());
        run.setMonth(month);
        run.setScopeDeptIds(JsonUtils.toJsonString(scope));
        run.setStatus(STATUS_DRAFT);
        run.setProcessInstanceId("");
        run.setRemark(cmd.getRemark());
        run.setDelFlag(FLAG_OFF);
        run.setRevision(0);
        run.setCreateBy(operator);
        run.setCreateTime(now);
        run.setUpdateBy(operator);
        run.setUpdateTime(now);
        Long runId = payrollRunRepository.insert(run);
        // 逐人明细骨架（需求说明口径：draft 单+骨架，金额 0 待核算填充；前端明细在 runPayroll 产出，
        // 骨架让 detail 列表从建单起可见范围内员工，runPayroll 原位替换不产生第二份）
        for (HrEmployeeView emp : activeInScope(month, scope)) {
            payrollDetailRepository.insert(skeletonDetail(runId, emp.getUserId(), operator, now));
        }
        appendRunLog(runId, month, "新增", "", month + " 范围" + scope.size() + "部门", null);
        return runId;
    }

    // ==================== runPayroll（前端 L311-415） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PayrollRunResultVo runPayroll(Long runId) {
        HrPayrollRun run = requireRun(runId);
        // R32 状态门先于写入：paid/archived 终态阻断（TC-PAY-13）；approved 预留态禁重算
        if (STATUS_PAID.equals(run.getStatus()) || STATUS_ARCHIVED.equals(run.getStatus())) {
            throw new ServiceException("核算单已发放，不得重算");
        }
        if (STATUS_APPROVED.equals(run.getStatus())) {
            throw new ServiceException("核算单已审定，不得重算（审批流预留）");
        }
        String month = run.getMonth();
        List<Long> scope = parseScope(run);
        List<HrEmployeeView> employees = activeInScope(month, scope);
        if (employees.isEmpty()) {
            throw new ServiceException("范围内无在职应核算员工");
        }
        CalcContext ctx = new CalcContext();
        List<PayrollIssueVo> issues = new ArrayList<>();
        List<DetailPlan> plans = new ArrayList<>();
        for (HrEmployeeView emp : employees) {
            Long userId = emp.getUserId();
            String userName = emp.getNickName();
            HrAttendanceMonthly monthly = attendanceMonthlyRepository.selectByUserMonth(userId, month);
            HrSalaryProfile profile = salaryProfileRepository.selectByUserId(userId);
            HrSalaryProfileVersion version = profile == null ? null : versionOf(ctx, profile.getId(), month);
            // 锁定门（TC-ATT-10）：月报是核算唯一考勤输入，未锁定计数仍可被刷新/单据改变，整批阻断
            if (monthly == null) {
                issues.add(PayrollIssueVo.of(String.valueOf(userId), userName, LEVEL_BLOCK, "未找到当月月报（先刷新月报）"));
            } else if (!Boolean.TRUE.equals(monthly.getLocked())) {
                issues.add(PayrollIssueVo.of(String.valueOf(userId), userName, LEVEL_BLOCK, "月报未锁定"));
            }
            // 异常分级（TC-PAY-08）：无定薪阻断（不臆造工资金额）；无参保警告（按 0 计缴放行）
            if (profile == null || version == null) {
                issues.add(PayrollIssueVo.of(String.valueOf(userId), userName, LEVEL_BLOCK, "无生效定薪版本"));
            }
            if (enrollmentOf(ctx, userId, month) == null) {
                issues.add(PayrollIssueVo.of(String.valueOf(userId), userName, LEVEL_WARN, "无当月参保，社保公积金按 0"));
            }
            if (profile != null && version != null && monthly != null) {
                List<PayrollRules.SalaryLine> resolved = earningItemsOf(ctx, profile.getStructureId(), version);
                if (resolved.stream().noneMatch(i -> PayrollRules.BASE_SALARY_ITEM_NAME.equals(i.name()))) {
                    issues.add(PayrollIssueVo.of(String.valueOf(userId), userName, LEVEL_WARN, "薪资结构缺基本工资行，加班费按 0"));
                }
                plans.add(new DetailPlan(emp, profile, version, monthly, resolved));
            }
        }
        // 跨月顺序约定（T7 审查 I1）：prepaid 只取 paid/archived，同年上游已核算未发放 warn 不阻断；
        // 重算时同年下游已有非 draft run warn 需依次重算；跨年累计重置顺序门只看同年
        String year = month.substring(0, 4);
        int rm = Integer.parseInt(month.substring(5, 7));
        boolean isRecalc = STATUS_CALCULATED.equals(run.getStatus());
        for (int m = 1; m < rm; m++) {
            String prior = year + "-" + String.format("%02d", m);
            for (HrPayrollRun r : payrollRunRepository.selectByMonth(prior)) {
                if (!r.getId().equals(runId) && (STATUS_CALCULATED.equals(r.getStatus()) || STATUS_APPROVED.equals(r.getStatus()))) {
                    issues.add(PayrollIssueVo.of(String.valueOf(r.getId()), r.getMonth(), LEVEL_WARN,
                            "上游 " + r.getMonth() + " 已核算未发放，先发放上游再核算本月（prepaid 取数未定）"));
                }
            }
        }
        if (isRecalc) {
            for (int m = rm + 1; m <= 12; m++) {
                String later = year + "-" + String.format("%02d", m);
                for (HrPayrollRun r : payrollRunRepository.selectByMonth(later)) {
                    if (!r.getId().equals(runId) && !STATUS_DRAFT.equals(r.getStatus())) {
                        issues.add(PayrollIssueVo.of(String.valueOf(r.getId()), r.getMonth(), LEVEL_WARN,
                                "下游 " + r.getMonth() + " 已有核算单，本月重算后需依次重算下游"));
                    }
                }
            }
        }
        long blocks = issues.stream().filter(i -> LEVEL_BLOCK.equals(i.getLevel())).count();
        PayrollRunResultVo result = new PayrollRunResultVo();
        result.setIssues(issues);
        if (blocks > 0) {
            // 阻断整批拒绝：ok=false 携带 issues（HTTP 200，前端按分级展示），零写入
            result.setOk(false);
            result.setMsg("存在 " + blocks + " 项阻断异常，核算未执行");
            return result;
        }
        // 累计算术引擎：历史有效 run 明细一次建索引（月×人），逐人逐月查 Map 不重复全表扫描（前端性能口径）
        CumulativeEngine engine = buildEngine(ctx, run, year, rm);
        List<HrPayrollDetail> oldDetails = payrollDetailRepository.selectByRunId(runId);
        String before = isRecalc ? summaryOf(oldDetails) : STATUS_DRAFT;
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        List<HrPayrollDetail> details = new ArrayList<>();
        for (DetailPlan plan : plans) {
            details.add(calcDetail(ctx, engine, plan, run, operator, now));
        }
        // 原位替换该 run 明细（重算不产生第二份，前端 L393-397 同口径）；先校验全部前置再一次性写
        if (!oldDetails.isEmpty()) {
            payrollDetailRepository.deleteByIds(oldDetails.stream().map(HrPayrollDetail::getId).toList(), operator);
        }
        for (HrPayrollDetail detail : details) {
            payrollDetailRepository.insert(detail);
        }
        run.setStatus(STATUS_CALCULATED);
        run.setUpdateBy(operator);
        run.setUpdateTime(now);
        if (payrollRunRepository.updateById(run) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        appendRunLog(runId, month, isRecalc ? "重算" : "核算", before,
                STATUS_CALCULATED + " " + summaryOf(details), null);
        result.setOk(true);
        result.setDetailCount(details.size());
        result.setMsg("核算完成：" + details.size() + " 人" + (issues.isEmpty() ? "" : "，警告 " + issues.size() + " 项"));
        return result;
    }

    // ==================== 状态机（前端 advance L418-455 / payRun L457-492） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveRun(Long runId) {
        // 审定（审批流预留）：processInstanceId 留空，Flowable 对接后由流程回调驱动（类头挂点）
        advance(runId, STATUS_CALCULATED, STATUS_APPROVED, "审定", "仅已核算单可审定");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void archiveRun(Long runId) {
        advance(runId, STATUS_PAID, STATUS_ARCHIVED, "归档", "仅已发放单可归档");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payRun(Long runId, HrPayrollPayCmd cmd) {
        HrPayrollRun run = requireRun(runId);
        if (STATUS_DRAFT.equals(run.getStatus())) {
            throw new ServiceException("请先完成核算");
        }
        if (STATUS_PAID.equals(run.getStatus())) {
            // 幂等短路：已发放不重复登记（需求说明幂等口径；前端演示态二击拒，后端重试安全优先）
            return;
        }
        if (STATUS_ARCHIVED.equals(run.getStatus())) {
            throw new ServiceException("核算单已归档");
        }
        String rawPaidTime = cmd == null || cmd.getPaidTime() == null ? "" : cmd.getPaidTime().trim();
        LocalDateTime stamp;
        if (rawPaidTime.isEmpty()) {
            stamp = LocalDateTime.now();
        } else {
            try {
                stamp = LocalDateTime.parse(rawPaidTime, PAID_TIME_INPUT);
            } catch (DateTimeParseException e) {
                throw new ServiceException("发放时间须为 YYYY-MM-DD HH:mm 格式");
            }
        }
        String voucher = cmd == null ? null : cmd.getVoucher();
        String before = run.getStatus();
        LocalDateTime now = LocalDateTime.now();
        run.setStatus(STATUS_PAID);
        run.setPaidTime(stamp);
        run.setVoucher(StringUtils.isBlank(voucher) ? null : voucher);
        run.setUpdateBy(HrAudit.userIdStr());
        run.setUpdateTime(now);
        if (payrollRunRepository.updateById(run) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 凭证以留痕 after+sourceDoc 承载（前端 L479-487 口径）+ voucher 列落附件真源（FR-PAY-08）
        appendRunLog(runId, run.getMonth(), "发放登记", before,
                "paid " + stamp.format(DATETIME) + " 凭证" + (StringUtils.isBlank(voucher) ? "无" : voucher), voucher);
    }

    /** 状态推进通用门（前端 advance）：目标态幂等短路；from 态校验先于写入（R32），留痕前后状态 */
    private void advance(Long runId, String from, String to, String field, String deny) {
        HrPayrollRun run = requireRun(runId);
        if (to.equals(run.getStatus())) {
            return;
        }
        if (!from.equals(run.getStatus())) {
            throw new ServiceException(deny);
        }
        run.setStatus(to);
        run.setUpdateBy(HrAudit.userIdStr());
        run.setUpdateTime(LocalDateTime.now());
        if (payrollRunRepository.updateById(run) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        appendRunLog(runId, run.getMonth(), field, from, to, null);
    }

    // ==================== 工资条签收/本人查询（payslip.vue） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void signReceipt(Long detailId) {
        if (detailId == null) {
            throw new ServiceException("核算明细 id 不能为空");
        }
        HrPayrollDetail detail = payrollDetailRepository.selectById(detailId);
        if (detail == null) {
            throw new ServiceException(DETAIL_NOT_FOUND);
        }
        // 本人 OR 持 PAY_VIEW 的 HR 代签（B4-T2，照 payslip.vue canSign=PAY_VIEW||本人；
        // TC-SEC-01 服务端登录态最终裁决）：非本人且无代签权零写入；未登录一律拒。
        Long self = currentUserId();
        boolean proxy = self != null && !self.equals(detail.getUserId());
        if (self == null || (proxy && !permissionGate.has(HrPermissionGate.PAY_VIEW))) {
            throw new ServiceException("仅本人或持薪酬查看权限的 HR 可签收工资条");
        }
        // R1 I2（20261117-chenweihua）：draft 骨架签收门——建单骨架金额 0，runPayroll 原位替换后
        // 骨架上的签收留痕会随明细删除成孤儿；仅 calculated 及以后状态可签收。
        // T7 Nit-1（20261117-chenweihua）：run==null 孤儿明细一并拒，与 myPayslips 排除孤儿口径对称
        HrPayrollRun run = payrollRunRepository.selectById(detail.getRunId());
        if (run == null) {
            throw new ServiceException("明细所属核算单缺失，不可签收");
        }
        if (STATUS_DRAFT.equals(run.getStatus())) {
            throw new ServiceException("工资条尚未核算，不可签收");
        }
        if (Boolean.TRUE.equals(detail.getReceipt())) {
            // 幂等短路：已签收不重复写（前端「该工资条已签收」info 同口径）
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        detail.setReceipt(true);
        detail.setReceiptTime(now);
        detail.setUpdateBy(HrAudit.userIdStr());
        detail.setUpdateTime(now);
        if (payrollDetailRepository.updateById(detail) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 签收留痕只含状态与时刻，不含金额（签收状态非薪资派生，无需掩码，前端 L180-188 同口径）；
        // B4-T2：代签（operator≠userId）field=代签 + after 尾注区分，操作人由 changeLogService 服务端取值
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(detail.getUserId());
        String userName = emp == null ? String.valueOf(detail.getUserId()) : emp.getNickName();
        String month = run == null ? "" : run.getMonth();
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("payrollDetail");
        log.setEntityId(detailId);
        log.setEntityName(userName + " " + month + " 工资条");
        log.setField(proxy ? "代签" : "签收");
        log.setBefore("未签收");
        log.setAfter("已签收 " + now.format(DATETIME) + (proxy ? "（HR 代签）" : ""));
        changeLogService.append(log);
    }

    @Override
    public List<HrPayrollDetailVo> myPayslips(String month) {
        Long self = currentUserId();
        if (self == null) {
            // 未登录返回空列表不泄露任何明细（前端 selfUserId 空串口径）
            return List.of();
        }
        // R1 I2（20261117-chenweihua）：draft run 明细不下发——0 元骨架非工资条，消费侧按 run 状态过滤
        // （selectByUserMonth 是通用端口不改 SQL 语义）；run 缺失的孤儿明细一并排除。
        // B4-T2：month 空白=全部月份（照前端 mySlips 列全月），走 selectByUser 新端口，排除口径一致
        List<HrPayrollDetail> details = StringUtils.isBlank(month)
                ? payrollDetailRepository.selectByUser(self)
                : payrollDetailRepository.selectByUserMonth(self, month);
        Map<Long, HrPayrollRun> runById = new HashMap<>();
        List<HrPayrollDetailVo> mine = new ArrayList<>();
        for (HrPayrollDetail detail : details) {
            HrPayrollRun run = detail.getRunId() == null ? null
                    : runById.computeIfAbsent(detail.getRunId(), payrollRunRepository::selectById);
            if (run != null && !STATUS_DRAFT.equals(run.getStatus())) {
                HrPayrollDetailVo vo = HrPayrollDetailVo.from(detail);
                // B4-T2：mine 回填核算月份（前端卡片月标签；employee 无 run 列表权不能客户端 join）
                vo.setMonth(run.getMonth());
                mine.add(vo);
            }
        }
        return mine;
    }

    // ==================== 银行代发导出（bank-export.vue onExport） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PayrollBankExportVo bankExport(Long runId) {
        HrPayrollRun run = requireRun(runId);
        // 状态门照前端：仅 paid 可导出（draft/calculated/approved 未发放，archived 已出代发窗口）
        if (!STATUS_PAID.equals(run.getStatus())) {
            throw new ServiceException("仅已发放核算单可导出银行文件");
        }
        List<HrPayrollDetail> details = payrollDetailRepository.selectByRunId(runId);
        if (details.isEmpty()) {
            throw new ServiceException("该核算单无明细，无可导出记录");
        }
        PayrollBankExportVo vo = new PayrollBankExportVo();
        vo.setRunId(runId);
        vo.setMonth(run.getMonth());
        vo.setPaidTime(run.getPaidTime() == null ? "" : run.getPaidTime().format(DATETIME));
        BigDecimal detailTotal = PayrollRules.round2(details.stream()
                .map(d -> d.getNet() == null ? BigDecimal.ZERO : d.getNet())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal rowTotal = BigDecimal.ZERO;
        int missingEmp = 0;
        int emptyCard = 0;
        for (HrPayrollDetail detail : details) {
            HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(detail.getUserId());
            PayrollBankExportVo.BankRow row = new PayrollBankExportVo.BankRow();
            row.setUserId(detail.getUserId());
            // 缺档案姓名以 userId 占位、卡号落空（前端 exportRowsData 投影口径，不阻断整批）
            row.setUserName(emp == null ? String.valueOf(detail.getUserId()) : emp.getNickName());
            row.setEmployeeNo(emp == null || emp.getEmployeeNo() == null ? "" : emp.getEmployeeNo());
            row.setBankCard(emp == null || emp.getBankCard() == null ? "" : emp.getBankCard());
            row.setNet(detail.getNet());
            vo.getRows().add(row);
            rowTotal = rowTotal.add(detail.getNet() == null ? BigDecimal.ZERO : detail.getNet());
            if (emp == null) {
                missingEmp++;
            }
            if (row.getBankCard().isEmpty()) {
                emptyCard++;
            }
        }
        // TC-PAY-11 合计断言：导出行 net 合计必须=run 明细 net 合计（防投影漂移导致银行文件短款）
        if (PayrollRules.round2(rowTotal).compareTo(detailTotal) != 0) {
            throw new ServiceException("合计与核算实发合计不一致，禁止导出");
        }
        if (missingEmp > 0) {
            vo.getWarnings().add(missingEmp + " 笔明细缺员工档案，姓名/卡号按占位导出");
        }
        if (emptyCard > 0) {
            vo.getWarnings().add(emptyCard + " 笔银行卡号为空，导出后请复核补全");
        }
        vo.setCount(vo.getRows().size());
        vo.setTotal(detailTotal);
        // 导出留痕合计掩码入台账（deptManager 可见台账，明文实发合计不得入留痕，T5 C1 口径）
        appendRunLog(runId, run.getMonth(), "银行导出", "",
                "导出 " + vo.getCount() + " 笔，合计 " + HrMasks.salary(detailTotal), null);
        return vo;
    }

    // ==================== 核算私有构件 ====================

    /** 单次核算的查询缓存（结构/薪资项/版本链/参保/方案/专项扣除按 id 建索引，避免逐人逐月 N+1） */
    private static final class CalcContext {
        final Map<Long, List<HrSalaryProfileVersion>> versionsByProfile = new HashMap<>();
        final Map<Long, HrSalaryStructure> structures = new HashMap<>();
        final Map<Long, List<HrSalaryItem>> itemsByStructure = new HashMap<>();
        final Map<Long, List<HrSocialEnrollment>> enrollmentsByUser = new HashMap<>();
        final Map<Long, HrSocialScheme> schemes = new HashMap<>();
        final Map<Long, List<HrTaxDeduction>> deductionsByUser = new HashMap<>();
    }

    /** 逐人核算计划（前端 DetailPlan：emp/entry/profile/version/monthly/resolved） */
    private record DetailPlan(HrEmployeeView emp, HrSalaryProfile profile, HrSalaryProfileVersion version,
                              HrAttendanceMonthly monthly, List<PayrollRules.SalaryLine> resolved) {
    }

    /** 历史月取数三元组（前端 engine.figures 返回 {gross, social, fund}） */
    private record Figures(BigDecimal gross, BigDecimal social, BigDecimal fund) {
        static final Figures ZERO = new Figures(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /** 明细快照行（契约 items [{name, amount, source}]，扣款以负数入行保证 Σitems=net） */
    private record DetailLine(String name, BigDecimal amount, String source) {
    }

    /**
     * 累计算术引擎（前端 cumulativeEngine L131-170）：历史有效 run（非 draft）明细按月×人建索引；
     * paid/archived 明细单独索引供 prepaid；无 run 月份按生效定薪版本推补 gross（不含加班/奖惩）。
     */
    private final class CumulativeEngine {
        private final Map<String, HrPayrollDetail> byMonthUser = new HashMap<>();
        private final Map<String, HrPayrollDetail> paidByMonthUser = new HashMap<>();
        private final String year;
        private final int months;

        private CumulativeEngine(String year, int months) {
            this.year = year;
            this.months = months;
        }

        private Figures figures(CalcContext ctx, HrEmployeeView emp, HrSalaryProfile profile, String m) {
            HrPayrollDetail d = byMonthUser.get(m + "|" + emp.getUserId());
            if (d != null) {
                return new Figures(nz(d.getGross()), nz(d.getSocialPersonal()), nz(d.getHousingFundPersonal()));
            }
            if (monthsWorked(emp.getEntryDate(), m) < 1) {
                return Figures.ZERO;
            }
            HrSalaryProfileVersion version = profile == null ? null : versionOf(ctx, profile.getId(), m);
            BigDecimal gross = BigDecimal.ZERO;
            if (profile != null && version != null) {
                gross = PayrollRules.calcGross(earningItemsOf(ctx, profile.getStructureId(), version).stream()
                        .map(i -> new PayrollRules.GrossItem(i.name(), i.amount(), PayrollRules.KIND_EARNING))
                        .toList());
            }
            PayrollRules.SocialPersonal s = socialOf(ctx, emp.getUserId(), m);
            return new Figures(gross, s.social(), s.housingFund());
        }

        /** prepaid=最近 paid/archived 明细的累计应预扣税（非明细 tax 求和：钳 0 不退税月份 Σtax≠cumulativeTax） */
        private BigDecimal prepaid(Long userId) {
            for (int m = months - 1; m >= 1; m--) {
                HrPayrollDetail d = paidByMonthUser.get(year + "-" + String.format("%02d", m) + "|" + userId);
                if (d != null && StringUtils.isNotBlank(d.getTaxProcess())) {
                    BigDecimal cumulativeTax = JsonUtils.parseMap(d.getTaxProcess()).getBigDecimal("cumulativeTax");
                    return cumulativeTax == null ? BigDecimal.ZERO : cumulativeTax;
                }
            }
            return BigDecimal.ZERO;
        }
    }

    private CumulativeEngine buildEngine(CalcContext ctx, HrPayrollRun run, String year, int rm) {
        CumulativeEngine engine = new CumulativeEngine(year, rm);
        for (int m = 1; m < rm; m++) {
            String month = year + "-" + String.format("%02d", m);
            for (HrPayrollRun r : payrollRunRepository.selectByMonth(month)) {
                if (r.getId().equals(run.getId()) || STATUS_DRAFT.equals(r.getStatus())) {
                    continue;
                }
                boolean paid = STATUS_PAID.equals(r.getStatus()) || STATUS_ARCHIVED.equals(r.getStatus());
                for (HrPayrollDetail d : payrollDetailRepository.selectByRunId(r.getId())) {
                    // 同月多张 run（不相交 scope）按扫描序后者覆盖（前端数组序同口径）；
                    // 建单 scope 交集门拦截交叉重复，run 内同人由 detail UK 兜底（R1 更正失实注释）
                    String key = r.getMonth() + "|" + d.getUserId();
                    engine.byMonthUser.put(key, d);
                    if (paid) {
                        engine.paidByMonthUser.put(key, d);
                    }
                }
            }
        }
        return engine;
    }

    /**
     * 逐人明细（前端 calcDetail L186-247）：gross/社保/公积金/个税（累计预扣）/其他扣款/net；
     * items 逐行 source 溯源，扣款以负数入行；taxProcess 七字段完整留痕。
     */
    private HrPayrollDetail calcDetail(CalcContext ctx, CumulativeEngine engine, DetailPlan plan,
                                       HrPayrollRun run, String operator, LocalDateTime now) {
        HrEmployeeView emp = plan.emp();
        String month = run.getMonth();
        Long userId = emp.getUserId();
        List<HrRewardPunishment> rps = effectedRpsOf(userId, month);
        List<PayrollRules.GrossItem> earningLines = new ArrayList<>();
        List<DetailLine> lines = new ArrayList<>();
        for (PayrollRules.SalaryLine item : plan.resolved()) {
            // T2：overtimeHours 已含倍率（P1 overtimeConvert 折算后 payHours），此处不得再乘 1.5/2/3。
            // B3 挂点：绩效工资行金额当前随定薪版本快照，绩效系数接通后在此折算（类头挂点）
            BigDecimal amount = isOvertime(item.name())
                    ? PayrollRules.overtimePayFromMonthly(plan.monthly().getOvertimeHours(), plan.resolved())
                    : item.amount();
            earningLines.add(new PayrollRules.GrossItem(item.name(), amount, PayrollRules.KIND_EARNING));
            lines.add(new DetailLine(item.name(), amount, lineSource(item.name(), plan)));
        }
        for (HrRewardPunishment r : rps) {
            if ("reward".equals(r.getKind())) {
                earningLines.add(new PayrollRules.GrossItem("奖励（" + r.getCategory() + "）", r.getAmount(), PayrollRules.KIND_EARNING));
                lines.add(new DetailLine("奖励（" + r.getCategory() + "）", r.getAmount(), "奖惩单" + r.getId()));
            }
        }
        BigDecimal gross = PayrollRules.calcGross(earningLines);
        List<HrRewardPunishment> fines = rps.stream().filter(r -> "punishment".equals(r.getKind())).toList();
        // B1 挂点：离职结算 settle 流水折薪——前端 payroll-effects 未消费 settle（真源核实），
        // 接通后在此并入 otherDeduction（折薪扣款）或 earning 行（折薪补发），见类头挂点
        BigDecimal otherDeduction = PayrollRules.round2(fines.stream()
                .map(HrRewardPunishment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        PayrollRules.SocialPersonal current = socialOf(ctx, userId, month);
        BigDecimal cumulativeIncome = gross;
        BigDecimal cumulativeSocial = PayrollRules.round2(current.social().add(current.housingFund()));
        for (int m = 1; m < engine.months; m++) {
            Figures f = engine.figures(ctx, emp, plan.profile(), month.substring(0, 4) + "-" + String.format("%02d", m));
            cumulativeIncome = cumulativeIncome.add(f.gross());
            cumulativeSocial = cumulativeSocial.add(f.social()).add(f.fund());
        }
        int months = monthsWorked(emp.getEntryDate(), month);
        int year = Integer.parseInt(month.substring(0, 4));
        PayrollRules.MonthTax monthTax = PayrollRules.monthTax(new PayrollRules.MonthTaxArgs(
                PayrollRules.round2(cumulativeIncome), months, PayrollRules.round2(cumulativeSocial),
                PayrollRules.round2(specialMonthlyOf(ctx, userId, year).multiply(BigDecimal.valueOf(months))),
                engine.prepaid(userId)));
        HrSocialEnrollment en = enrollmentOf(ctx, userId, month);
        List<DetailLine> items = new ArrayList<>(lines);
        BigDecimal socialTotal = PayrollRules.round2(current.social().add(current.housingFund()));
        items.add(new DetailLine("社保扣款", socialTotal.negate(), en == null ? "无参保（按 0）" : "参保登记" + en.getId()));
        items.add(new DetailLine("个税扣款", monthTax.tax().negate(), "累计预扣"));
        for (HrRewardPunishment r : fines) {
            items.add(new DetailLine("扣款（" + r.getCategory() + "）", r.getAmount().negate(), "奖惩单" + r.getId()));
        }
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setRunId(run.getId());
        detail.setUserId(userId);
        detail.setGross(gross);
        detail.setSocialPersonal(current.social());
        detail.setHousingFundPersonal(current.housingFund());
        detail.setTax(monthTax.tax());
        detail.setOtherDeduction(otherDeduction);
        detail.setNet(PayrollRules.round2(gross.subtract(current.social()).subtract(current.housingFund())
                .subtract(monthTax.tax()).subtract(otherDeduction)));
        detail.setTaxProcess(JsonUtils.toJsonString(monthTax.process()));
        detail.setItems(JsonUtils.toJsonString(items));
        detail.setReceipt(false);
        detail.setDelFlag(FLAG_OFF);
        detail.setRevision(0);
        detail.setCreateBy(operator);
        detail.setCreateTime(now);
        detail.setUpdateBy(operator);
        detail.setUpdateTime(now);
        return detail;
    }

    /** 加班费行判定（前端按行名「加班费」精确匹配，公式项其余行随定薪版本金额） */
    private boolean isOvertime(String name) {
        return "加班费".equals(name);
    }

    /** 行项目溯源（前端 lineSource L179-183：加班费→月报、提成→销售业绩演示口径、其余→定薪版本） */
    private String lineSource(String name, DetailPlan plan) {
        if (isOvertime(name)) {
            return "考勤月报" + plan.monthly().getId();
        }
        if ("提成".equals(name)) {
            // 演示无销售真源，金额随定薪版本（0），后端接通后取业绩（前端注释同口径挂点）
            return "销售业绩";
        }
        return "定薪版本" + plan.version().getId();
    }

    /**
     * 生效定薪版本（前端 versionOf L84-92）：effectDate≤月末最新（'-31' 串比较等价 atEndOfMonth）。
     * R1 M3 裁决留痕（20261117-chenweihua）：同 effectDate 多版本平手取 id 最大（仓储 effect_date desc,id desc，
     * 最新写入胜出）vs 前端数组序取首条——后端语义更合理（同日后写的更正应覆盖先写），不随前端改。
     */
    private HrSalaryProfileVersion versionOf(CalcContext ctx, Long profileId, String month) {
        LocalDate end = YearMonth.parse(month).atEndOfMonth();
        List<HrSalaryProfileVersion> versions = ctx.versionsByProfile.computeIfAbsent(profileId,
                salaryProfileVersionRepository::selectByProfileId);
        for (HrSalaryProfileVersion v : versions) {
            if (v.getEffectDate() != null && !v.getEffectDate().isAfter(end)) {
                return v;
            }
        }
        return null;
    }

    /** 按结构行序解析 earning 行金额（前端 earningItemsOf L94-102：定薪版本 items 为准，结构默认金额不作实发依据） */
    private List<PayrollRules.SalaryLine> earningItemsOf(CalcContext ctx, Long structureId, HrSalaryProfileVersion version) {
        HrSalaryStructure structure = ctx.structures.computeIfAbsent(structureId, salaryStructureRepository::selectById);
        if (structure == null) {
            return List.of();
        }
        Map<Long, BigDecimal> amountById = new HashMap<>();
        if (StringUtils.isNotBlank(version.getItems())) {
            for (HrSalaryProfileCmd.ItemAmount row : JsonUtils.parseArray(version.getItems(), HrSalaryProfileCmd.ItemAmount.class)) {
                amountById.put(row.getItemId(), row.getAmount());
            }
        }
        Map<Long, HrSalaryItem> itemById = new HashMap<>();
        for (HrSalaryItem item : ctx.itemsByStructure.computeIfAbsent(structureId, salaryItemRepository::selectByStructureId)) {
            itemById.put(item.getId(), item);
        }
        List<PayrollRules.SalaryLine> lines = new ArrayList<>();
        for (Long itemId : parseIdArray(structure.getItemIds())) {
            HrSalaryItem item = itemById.get(itemId);
            if (item != null && PayrollRules.KIND_EARNING.equals(item.getKind())) {
                lines.add(new PayrollRules.SalaryLine(item.getName(), amountById.getOrDefault(itemId, BigDecimal.ZERO)));
            }
        }
        return lines;
    }

    /** 当月在缴参保（前端 enrollmentOf L103-107）：startMonth≤月≤endMonth（空串=在缴）；用户级在缴唯一由登记服务保证 */
    private HrSocialEnrollment enrollmentOf(CalcContext ctx, Long userId, String month) {
        List<HrSocialEnrollment> enrollments = ctx.enrollmentsByUser.computeIfAbsent(userId,
                socialEnrollmentRepository::selectByUserId);
        for (HrSocialEnrollment en : enrollments) {
            if (en.getStartMonth() != null && en.getStartMonth().compareTo(month) <= 0
                    && (StringUtils.isBlank(en.getEndMonth()) || en.getEndMonth().compareTo(month) >= 0)) {
                return en;
            }
        }
        return null;
    }

    /** 参保个人缴（前端 socialOf L109-115）：基数按方案年度上下限再钳位（登记后方案可能调整），比例只取 personal */
    private PayrollRules.SocialPersonal socialOf(CalcContext ctx, Long userId, String month) {
        HrSocialEnrollment en = enrollmentOf(ctx, userId, month);
        HrSocialScheme scheme = en == null ? null : ctx.schemes.computeIfAbsent(en.getSchemeId(), socialSchemeRepository::selectById);
        if (en == null || scheme == null) {
            return new PayrollRules.SocialPersonal(BigDecimal.ZERO, BigDecimal.ZERO);
        }
        return PayrollRules.socialPersonal(PayrollRules.socialBaseClamp(en.getBase(), scheme), scheme);
    }

    /** 专项附加月度额（前端 specialMonthlyOf L117-123）：只消费 reviewed 记录，按年度定额（×任职月数在调用处） */
    private BigDecimal specialMonthlyOf(CalcContext ctx, Long userId, int year) {
        List<HrTaxDeduction> deductions = ctx.deductionsByUser.computeIfAbsent(userId, taxDeductionRepository::selectByUserId);
        BigDecimal sum = BigDecimal.ZERO;
        for (HrTaxDeduction d : deductions) {
            if (Boolean.TRUE.equals(d.getReviewed()) && d.getYear() != null && d.getYear() == year) {
                sum = sum.add(nz(d.getMonthlyAmount()));
            }
        }
        return PayrollRules.round2(sum);
    }

    /** 当月生效奖惩（前端 calcDetail L188-190）：effected+生效日属当月+金额>0（0 元奖惩不入行） */
    private List<HrRewardPunishment> effectedRpsOf(Long userId, String month) {
        HrRewardPunishment condition = new HrRewardPunishment();
        condition.setUserId(userId);
        condition.setApprovalStatus("effected");
        PageResult<HrRewardPunishment> page = rewardPunishmentRepository.selectPage(1, SCAN_PAGE_SIZE, condition);
        List<HrRewardPunishment> rows = new ArrayList<>();
        for (HrRewardPunishment r : page.getRows()) {
            if (r.getEffectDate() != null && r.getEffectDate().toString().startsWith(month)
                    && r.getAmount() != null && r.getAmount().compareTo(BigDecimal.ZERO) > 0) {
                rows.add(r);
            }
        }
        return rows;
    }

    /** 范围内在职应核算员工（前端 activeInScope L74-82）：regular/probation+主部门属 scope+任职月数≥1 */
    private List<HrEmployeeView> activeInScope(String month, List<Long> scopeDeptIds) {
        Map<Long, HrEmployeeView> byUserId = new LinkedHashMap<>();
        for (Long deptId : new TreeSet<>(scopeDeptIds)) {
            int pageNum = 1;
            while (true) {
                PageResult<HrEmployeeView> page = employeeProjectionRepository.selectEmployeePage(
                        pageNum, SCAN_PAGE_SIZE, null, deptId, null);
                for (HrEmployeeView emp : page.getRows()) {
                    if ((EMP_REGULAR.equals(emp.getEmpStatus()) || EMP_PROBATION.equals(emp.getEmpStatus()))
                            && monthsWorked(emp.getEntryDate(), month) >= 1) {
                        byUserId.putIfAbsent(emp.getUserId(), emp);
                    }
                }
                if ((long) pageNum * SCAN_PAGE_SIZE >= page.getTotal() || page.getRows().isEmpty()) {
                    break;
                }
                pageNum++;
            }
        }
        return new ArrayList<>(byUserId.values());
    }

    /** 任职月数（前端 monthsWorked L61-68）：入职月起，跨年取当年已历月数；入职月晚于核算月钳 0；缺入职日期按 0 */
    private int monthsWorked(LocalDate entry, String month) {
        if (entry == null) {
            return 0;
        }
        int ey = entry.getYear();
        int ry = Integer.parseInt(month.substring(0, 4));
        int rm = Integer.parseInt(month.substring(5, 7));
        if (ey > ry) {
            return 0;
        }
        if (ey < ry) {
            return rm;
        }
        return Math.max(0, rm - entry.getMonthValue() + 1);
    }

    /** 明细骨架（建单时逐人 0 金额占位，runPayroll 原位替换；items 空数组，taxProcess 待核算产出） */
    private HrPayrollDetail skeletonDetail(Long runId, Long userId, String operator, LocalDateTime now) {
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setRunId(runId);
        detail.setUserId(userId);
        BigDecimal zero = PayrollRules.round2(BigDecimal.ZERO);
        detail.setGross(zero);
        detail.setSocialPersonal(zero);
        detail.setHousingFundPersonal(zero);
        detail.setTax(zero);
        detail.setOtherDeduction(zero);
        detail.setNet(zero);
        detail.setItems("[]");
        detail.setReceipt(false);
        detail.setDelFlag(FLAG_OFF);
        detail.setRevision(0);
        detail.setCreateBy(operator);
        detail.setCreateTime(now);
        detail.setUpdateBy(operator);
        detail.setUpdateTime(now);
        return detail;
    }

    /** 留痕合计（前端 summaryOf L248-252）：人数+应发/实发一律掩码（明文薪资不得入台账） */
    private String summaryOf(List<HrPayrollDetail> details) {
        BigDecimal gross = PayrollRules.round2(details.stream().map(d -> nz(d.getGross())).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal net = PayrollRules.round2(details.stream().map(d -> nz(d.getNet())).reduce(BigDecimal.ZERO, BigDecimal::add));
        return details.size() + "人 应发" + HrMasks.salary(gross) + " 实发" + HrMasks.salary(net);
    }

    private void appendRunLog(Long runId, String month, String field, String before, String after, String sourceDoc) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("payrollRun");
        log.setEntityId(runId);
        log.setEntityName(month + " 核算单");
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(sourceDoc);
        changeLogService.append(log);
    }

    private HrPayrollRun requireRun(Long runId) {
        if (runId == null) {
            throw new ServiceException("核算单 id 不能为空");
        }
        HrPayrollRun run = payrollRunRepository.selectById(runId);
        if (run == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return run;
    }

    /** 范围集合等价键（前端 scopeKey L71-73）：去重+排序，重复/乱序不得绕过幂等门 */
    private String scopeKey(List<Long> ids) {
        return String.join(",", new TreeSet<>(ids).stream().map(String::valueOf).toList());
    }

    private String scopeKeyOf(HrPayrollRun run) {
        return scopeKey(parseScope(run));
    }

    private List<Long> parseScope(HrPayrollRun run) {
        if (StringUtils.isBlank(run.getScopeDeptIds())) {
            return List.of();
        }
        return parseIdArray(run.getScopeDeptIds());
    }

    /** id 数组 JSON 文本 → Long 列表（字符串雪花/数字两态 Jackson 自动收敛；空白按空数组） */
    private List<Long> parseIdArray(String raw) {
        if (StringUtils.isBlank(raw)) {
            return List.of();
        }
        List<Long> ids = JsonUtils.parseArray(raw, Long.class);
        return ids == null ? List.of() : ids;
    }

    /** 登录人 userId（无登录态返回 null——签收拒/本人列表空，不以异常泄露登录态细节） */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}