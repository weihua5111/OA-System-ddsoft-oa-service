package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.attendance.service.AttendanceAggregateService;
import org.flowengine.hr.application.attendance.service.AttRequestEffectService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.attendance.support.AttendanceRules.RequestDoc;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.attendance.repository.HrPunchRecordRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 假勤单据联动服务实现（前端 attendance-effects.ts freezeLeave L157/unfreezeLeave L195/
 * effectLeave L229/effectOvertime L264/effectPunchFix L309/effectAttRequest L327 逐字口径，
 * 状态门照 demo/logic.ts TRANSITIONS + request.vue onAction 编排）。
 * 20261117-chenweihua：裁决红线——通用 CRUD 无副作用（T3 修复后），本服务是冻结/解冻/扣减/调休入账
 * 的唯一服务端写路径，单事务原子成对写余额+流水（不经通用 create，防前端后台态成对写叠加双份流水）。
 * 前端两条独立写（余额 update+流水 create）的原子性缺口由本服务 @Transactional 收口；
 * 并发扣减一致性由余额乐观锁（显式 revision）承担，冲突整体回滚（TC-ATT-06）。
 *
 * <p>幂等口径：submit 冻结守卫=本单 freeze−unfreeze 净额&gt;0 短路（前端 I2）；解冻按账本净额释放
 * （重复调用不叠加）；解冻按当前 doc 解析账本而非首条 freeze 流水的 balanceId（前端 I1：驳回→重提
 * 可改类型/员工/年份，按首条流水配对会把解冻落回旧账本致新账本 frozen 永久泄漏）；effect effected 短路。
 *
 * <p>锁定门禁（T5 需求说明，较前端 recalcDaily 单点检查更严）：单据生效涉及已锁定月报（覆盖人×日所在月，
 * 加班归属起始月）先于一切写入整体拒绝——锁定计数是 P2 薪酬冻结输入，生效不得使其漂移。
 *
 * <p>审批预留（需求 §9，Flowable 挂点，照 B0 OffboardingEffectServiceImpl）：approve/reject 当前为
 * HR 直接确认路径（hr:att:approve，Controller 复核）；Flowable 接入后由流程回调驱动本服务，
 * process_instance_id 恒空，不引 Flowable 依赖。
 */
@Service("attRequestEffectService")
@RequiredArgsConstructor
public class AttRequestEffectServiceImpl implements AttRequestEffectService {

    private final HrAttRequestRepository attRequestRepository;
    private final HrLeaveTypeRepository leaveTypeRepository;
    private final HrLeaveBalanceRepository leaveBalanceRepository;
    private final HrLeaveBalanceLogRepository leaveBalanceLogRepository;
    private final HrPunchRecordRepository punchRecordRepository;
    private final HrAttendanceMonthlyRepository monthlyRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final AttendanceShiftResolver shiftResolver;
    private final AttendanceAggregateService aggregateService;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String DOC_PENDING = "pending";
    private static final String DOC_APPROVED = "approved";
    private static final String DOC_REJECTED = "rejected";
    private static final String DOC_CANCELLED = "cancelled";
    private static final String DOC_EFFECTED = "effected";
    private static final String KIND_LEAVE = "leave";
    private static final String KIND_OVERTIME = "overtime";
    private static final String KIND_PUNCH_FIX = "punchFix";
    private static final String LOG_FREEZE = "freeze";
    private static final String LOG_UNFREEZE = "unfreeze";
    private static final String LOG_DEDUCT = "deduct";
    private static final String LOG_GRANT = "grant";
    private static final String COMP_TYPE_NAME = "调休";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考勤单据不存在或已删除";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 需要班次解析的单据类型（加班按原始时长/补卡恒 0，不消费班次——requestHours 分支口径） */
    private static final List<String> SHIFT_KINDS = List.of("leave", "businessTrip", "outing");
    /** 可撤销状态（前端 TRANSITIONS：cancelled/effected 无 cancel 迁移） */
    private static final Set<String> CANCELLABLE = Set.of(DOC_DRAFT, DOC_PENDING, DOC_APPROVED, DOC_REJECTED);

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        HrAttRequest doc = requireExists(id);
        // 状态门先于联动（前端 request.vue L212 R32：仅草稿可送审）
        if (!DOC_DRAFT.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅草稿可提交送审");
        }
        // 模型重校（前端 submit 前 requestModelError 同口径：草稿期间员工/类型/班次可能已变动）
        HrLeaveType leaveType = doc.getLeaveTypeId() == null ? null : leaveTypeRepository.selectById(doc.getLeaveTypeId());
        HrShift shift = SHIFT_KINDS.contains(doc.getKind())
                ? shiftResolver.resolveShift(doc.getUserId(), dateOf(doc.getStartTime())) : null;
        boolean employeeExists = employeeProjectionRepository.selectEmployeeByUserId(doc.getUserId()) != null;
        String error = AttendanceRules.requestModelError(viewOf(doc), employeeExists, shift, leaveType, List.of());
        if (!error.isEmpty()) {
            throw new ServiceException(error);
        }
        // 冻结先于状态流转（前端 L224-230：余额不足拒绝提交零写入；同事务内状态写冲突一并回滚冻结）
        freezeLeave(doc, shift, leaveType);
        transitionTo(doc, DOC_PENDING);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, String comment) {
        HrAttRequest doc = requireExists(id);
        requireTransition(doc, "approve", DOC_PENDING);
        markApproval(doc, comment);
        transitionTo(doc, DOC_APPROVED);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String comment) {
        HrAttRequest doc = requireExists(id);
        // 状态迁移预检先于解冻（前端 L238-245：approved+reject 非法，先解冻再抛错会白白释放冻结）
        requireTransition(doc, "reject", DOC_PENDING);
        unfreezeLeave(doc);
        markApproval(doc, comment);
        transitionTo(doc, DOC_REJECTED);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        HrAttRequest doc = requireExists(id);
        if (!CANCELLABLE.contains(doc.getApprovalStatus())) {
            throw new ServiceException(transitionMsg(doc.getApprovalStatus(), "cancel"));
        }
        // draft 无冻结、rejected 已解冻——净额<=0 短路，仅 pending/approved 实际释放（前端 L236 口径）
        unfreezeLeave(doc);
        transitionTo(doc, DOC_CANCELLED);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resubmit(Long id) {
        HrAttRequest doc = requireExists(id);
        // 20261117-chenweihua B1-T6：仅 rejected 可退回草稿（前端 TRANSITIONS rejected.resubmit=draft）。
        // rejected 在 reject 事务内已按净额解冻，此处零余额联动；draft 再 submit 时重新冻结。
        // 前端当前经 applyDocAction→通用 update 路由（status 字段不被通用 update 消费），
        // 本端点是服务端正路（B0 core resubmit 同口径）；前端改接专用端点归 B4 迁移任务（本任务禁改前端）。
        requireTransition(doc, "resubmit", DOC_REJECTED);
        transitionTo(doc, DOC_DRAFT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long id) {
        HrAttRequest doc = requireExists(id);
        // 幂等短路最先（前端 L328）
        if (DOC_EFFECTED.equals(doc.getApprovalStatus())) {
            return;
        }
        if (!DOC_APPROVED.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅已审批通过的假勤单据可生效");
        }
        List<LocalDate> dates = effectedDates(doc);
        // 锁定门禁先于一切写入（零写入拒绝）：非加班单覆盖人×日所在月，加班归属起始月
        for (String month : coveredMonths(doc, dates)) {
            HrAttendanceMonthly monthly = monthlyRepository.selectByUserMonth(doc.getUserId(), month);
            if (monthly != null && Boolean.TRUE.equals(monthly.getLocked())) {
                throw new ServiceException("该员工 " + month + " 月报已锁定，单据生效涉及该月一律拒绝");
            }
        }
        switch (doc.getKind() == null ? "" : doc.getKind()) {
            case KIND_LEAVE -> effectLeave(doc);
            case KIND_OVERTIME -> effectOvertime(doc);
            case KIND_PUNCH_FIX -> effectPunchFix(doc);
            // businessTrip/outing：无余额/打卡联动，日汇总覆盖由下方 recalcDaily 接管（前端 L344）
            default -> {
            }
        }
        transitionTo(doc, DOC_EFFECTED);
        // 生效落库后重算（同事务内后续查询可见 effected 状态，coveredHours 才计入本单）：
        // 补卡/请假/出差/外出重算覆盖人×日；加班不改日汇总（计薪时长由月报从单据聚合，前端 L355-364）
        if (KIND_OVERTIME.equals(doc.getKind())) {
            aggregateService.backfillOvertimeHours(doc.getUserId(), YearMonth.from(doc.getStartTime()).toString());
        } else {
            for (LocalDate date : dates) {
                aggregateService.recalcDaily(doc.getUserId(), date);
            }
        }
    }

    /**
     * 提交冻结（前端 freezeLeave L157-193）：deductBalance 校验（used+frozen 占额口径）通过后
     * frozen 落账+freeze 流水（amount=小时/8 天口径）。非账本类型（事假/病假等无余额行）不占额度放行；
     * 年假无该年度余额拒绝（先发放再申请）。
     */
    private void freezeLeave(HrAttRequest doc, HrShift shift, HrLeaveType type) {
        if (!KIND_LEAVE.equals(doc.getKind())) {
            return;
        }
        // 幂等守卫（前端 I2）：本单已持有冻结（净额>0）短路，防重试二次冻结叠加
        if (freezeNet(doc.getId()) > 0) {
            return;
        }
        if (type == null) {
            throw new ServiceException("假期类型不存在");
        }
        HrLeaveBalance balance = balanceOf(doc);
        if (balance == null) {
            if (Boolean.TRUE.equals(type.getAnnualQuota())) {
                throw new ServiceException("该年度无假期余额，请先发放");
            }
            return;
        }
        double hours = AttendanceRules.requestHours(viewOf(doc), shift, type, List.of());
        AttendanceRules.CheckResult check = AttendanceRules.deductBalance(balance, hours);
        if (!check.ok()) {
            throw new ServiceException(check.msg());
        }
        double days = round2(hours / AttendanceRules.HOURS_PER_DAY);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        balance.setFrozen(BigDecimal.valueOf(round2(nz(balance.getFrozen()) + days)));
        balance.setUpdateBy(operator);
        balance.setUpdateTime(now);
        requireSaved(leaveBalanceRepository.updateById(balance));
        appendLog(balance.getId(), LOG_FREEZE, days, doc.getId(), now, operator);
    }

    /**
     * 驳回/撤销解冻（前端 unfreezeLeave L195-226）：按账本净额释放（freeze−unfreeze），重复调用幂等。
     * 按当前 doc 解析账本（前端 I1 修复口径，跨账本解冻不落回旧账本）；净额>0 时当前 doc 即最新冻结账本。
     */
    private void unfreezeLeave(HrAttRequest doc) {
        if (!KIND_LEAVE.equals(doc.getKind())) {
            return;
        }
        double net = freezeNet(doc.getId());
        if (net <= 0) {
            return;
        }
        HrLeaveBalance balance = balanceOf(doc);
        if (balance == null) {
            throw new ServiceException("余额账本不存在，无法解冻");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        balance.setFrozen(BigDecimal.valueOf(Math.max(0, round2(nz(balance.getFrozen()) - net))));
        balance.setUpdateBy(operator);
        balance.setUpdateTime(now);
        requireSaved(leaveBalanceRepository.updateById(balance));
        appendLog(balance.getId(), LOG_UNFREEZE, net, doc.getId(), now, operator);
    }

    /**
     * 请假生效（前端 effectLeave L229-260）：used 扣减+释放本单冻结（净额与 frozen 取小防负），
     * 写 deduct+unfreeze 流水；生效时再校验 quota−used（审批期间额度可能被结算/调整收窄），
     * 不足整体拒绝零写入。hours 生效时重算（班次/类型可能已变动，前端 requestHours(doc) 同口径）。
     */
    private void effectLeave(HrAttRequest doc) {
        HrLeaveType type = doc.getLeaveTypeId() == null ? null : leaveTypeRepository.selectById(doc.getLeaveTypeId());
        if (type == null) {
            throw new ServiceException("假期类型不存在");
        }
        HrLeaveBalance balance = balanceOf(doc);
        if (balance == null) {
            if (Boolean.TRUE.equals(type.getAnnualQuota())) {
                throw new ServiceException("该年度无假期余额，请先发放");
            }
            return;
        }
        HrShift shift = shiftResolver.resolveShift(doc.getUserId(), dateOf(doc.getStartTime()));
        double hours = AttendanceRules.requestHours(viewOf(doc), shift, type, List.of());
        if (hours <= 0) {
            throw new ServiceException("请假时长须大于 0");
        }
        double days = round2(hours / AttendanceRules.HOURS_PER_DAY);
        double remain = round2(nz(balance.getQuota()) - nz(balance.getUsed()));
        if (days > remain + 1e-9) {
            throw new ServiceException("余额不足：剩余 " + fmt(remain) + " 天，本次需 " + fmt(days) + " 天");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        double release = round2(Math.min(freezeNet(doc.getId()), nz(balance.getFrozen())));
        if (release > 0) {
            appendLog(balance.getId(), LOG_UNFREEZE, release, doc.getId(), now, operator);
        }
        appendLog(balance.getId(), LOG_DEDUCT, days, doc.getId(), now, operator);
        balance.setFrozen(BigDecimal.valueOf(round2(nz(balance.getFrozen()) - release)));
        balance.setUsed(BigDecimal.valueOf(round2(nz(balance.getUsed()) + days)));
        balance.setUpdateBy(operator);
        balance.setUpdateTime(now);
        requireSaved(leaveBalanceRepository.updateById(balance));
        doc.setHours(BigDecimal.valueOf(hours));
    }

    /**
     * 加班生效（前端 effectOvertime L264-307，TC-ATT-07）：overtimeConvert 折算；调休 compHours
     * 按 8h=1 天 grant 入调休类型余额（无余额行自动建账，T7 交接口径）；法定假/工作日 compensatory
     * 强制 false（劳动法 §44：法定假 3 倍工资不得以调休替代，规则层已禁，此处同步单据字段防误配）。
     * 计薪 payHours 不直接落库——月报 overtimeHours 从已生效单据聚合回填（effect 尾部 backfill）。
     */
    private void effectOvertime(HrAttRequest doc) {
        double hours = AttendanceRules.requestHours(viewOf(doc), null, null, List.of());
        if (hours <= 0) {
            throw new ServiceException("加班时长须大于 0");
        }
        String dayKind = AttendanceRules.dayKindOf(dateOf(doc.getStartTime()), List.of());
        boolean toComp = Boolean.TRUE.equals(doc.getCompensatory()) && AttendanceRules.RESTDAY.equals(dayKind);
        AttendanceRules.OvertimeSplit split = AttendanceRules.overtimeConvert(hours, dayKind, toComp);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        if (split.compHours() > 0) {
            HrLeaveType compType = findCompType();
            if (compType == null) {
                throw new ServiceException("调休假期类型缺失，无法入账");
            }
            int year = doc.getStartTime().getYear();
            double days = round2(split.compHours() / AttendanceRules.HOURS_PER_DAY);
            HrLeaveBalance balance = leaveBalanceRepository.selectByUserTypeYear(doc.getUserId(), compType.getId(), year);
            if (balance == null) {
                // 自动建账（前端 L281：quota 0 起账再 += days；并发双建由 uk_hr_leave_balance 唯一索引兜底回滚）
                balance = new HrLeaveBalance();
                balance.setUserId(doc.getUserId());
                balance.setLeaveTypeId(compType.getId());
                balance.setYear(year);
                balance.setQuota(BigDecimal.valueOf(days));
                balance.setUsed(BigDecimal.ZERO);
                balance.setFrozen(BigDecimal.ZERO);
                balance.setDelFlag(FLAG_OFF);
                balance.setRevision(0);
                balance.setCreateBy(operator);
                balance.setCreateTime(now);
                balance.setUpdateBy(operator);
                balance.setUpdateTime(now);
                leaveBalanceRepository.insert(balance);
            } else {
                balance.setQuota(BigDecimal.valueOf(round2(nz(balance.getQuota()) + days)));
                balance.setUpdateBy(operator);
                balance.setUpdateTime(now);
                requireSaved(leaveBalanceRepository.updateById(balance));
            }
            appendLog(balance.getId(), LOG_GRANT, days, doc.getId(), now, operator);
        }
        doc.setHours(BigDecimal.valueOf(hours));
        doc.setOvertimeRate(BigDecimal.valueOf(AttendanceRules.overtimeRateOf(dayKind)));
        doc.setCompensatory(toComp);
    }

    /** 补卡生效（前端 effectPunchFix L309-324）：写 punchRecord(source='manual')；日汇总重算在 effect 统一触发 */
    private void effectPunchFix(HrAttRequest doc) {
        if (doc.getStartTime() == null) {
            throw new ServiceException("补卡时间须为 YYYY-MM-DD HH:mm 格式");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPunchRecord rec = new HrPunchRecord();
        rec.setUserId(doc.getUserId());
        rec.setPunchTime(doc.getStartTime());
        rec.setSource("manual");
        rec.setRemark(doc.getReason());
        rec.setDelFlag(FLAG_OFF);
        rec.setRevision(0);
        rec.setCreateBy(operator);
        rec.setCreateTime(now);
        rec.setUpdateBy(operator);
        rec.setUpdateTime(now);
        punchRecordRepository.insert(rec);
    }

    /**
     * 账本净额对账（前端 freezeNet L130-138）：freeze 合计−unfreeze 合计（按 sourceDoc），
     * 解冻/生效释放共用保证幂等。单据维度流水量级极小（freeze/unfreeze/deduct 数条），
     * selectPage 500 上限足够；超页退化风险与班次解析同级（演示态量级，后续可下推仓储专查）。
     */
    private double freezeNet(Long docId) {
        HrLeaveBalanceLog condition = new HrLeaveBalanceLog();
        condition.setSourceDoc(String.valueOf(docId));
        double net = 0;
        for (HrLeaveBalanceLog log : leaveBalanceLogRepository
                .selectPage(1, HrPages.MAX_PAGE_SIZE, condition).getRows()) {
            if (LOG_FREEZE.equals(log.getKind())) {
                net += nz(log.getAmount());
            } else if (LOG_UNFREEZE.equals(log.getKind())) {
                net -= nz(log.getAmount());
            }
        }
        return round2(net);
    }

    /** 按当前 doc 解析账本（前端 balanceOf：userId×leaveTypeId×startTime 年份） */
    private HrLeaveBalance balanceOf(HrAttRequest doc) {
        if (doc.getLeaveTypeId() == null || doc.getStartTime() == null) {
            return null;
        }
        return leaveBalanceRepository.selectByUserTypeYear(doc.getUserId(), doc.getLeaveTypeId(), doc.getStartTime().getYear());
    }

    /** 调休类型按名称解析（前端 hdb.leaveTypes.find(t => t.name === '调休')；类型量级远小于 500 上限） */
    private HrLeaveType findCompType() {
        return leaveTypeRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, null).getRows().stream()
                .filter(t -> COMP_TYPE_NAME.equals(t.getName())).findFirst().orElse(null);
    }

    /** 生效覆盖的人×日集合（前端 effectedDates L376-386）：补卡取当日；其余按起止逐日 */
    private List<LocalDate> effectedDates(HrAttRequest doc) {
        LocalDateTime start = doc.getStartTime();
        LocalDateTime end = KIND_PUNCH_FIX.equals(doc.getKind()) ? start : doc.getEndTime();
        if (start == null || end == null) {
            return List.of();
        }
        LocalDate from = start.toLocalDate();
        LocalDate to = end.toLocalDate();
        List<LocalDate> out = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            out.add(d);
        }
        return out;
    }

    /** 生效涉及的月报月份集合：加班归属起始月（跨月单口径），其余覆盖日所在月去重 */
    private Set<String> coveredMonths(HrAttRequest doc, List<LocalDate> dates) {
        Set<String> months = new LinkedHashSet<>();
        if (KIND_OVERTIME.equals(doc.getKind())) {
            if (doc.getStartTime() != null) {
                months.add(YearMonth.from(doc.getStartTime()).toString());
            }
            return months;
        }
        for (LocalDate date : dates) {
            months.add(YearMonth.from(date).toString());
        }
        return months;
    }

    private void appendLog(Long balanceId, String kind, double amount, Long docId,
                           LocalDateTime now, String operator) {
        HrLeaveBalanceLog log = new HrLeaveBalanceLog();
        log.setBalanceId(balanceId);
        log.setKind(kind);
        log.setAmount(BigDecimal.valueOf(round2(amount)));
        log.setLogTime(now);
        log.setSourceDoc(String.valueOf(docId));
        log.setCreateBy(operator);
        log.setCreateTime(now);
        leaveBalanceLogRepository.append(log);
    }

    /** 审批留痕服务端写（防伪造，B0 HrDocActionServiceImpl 同口径） */
    private void markApproval(HrAttRequest doc, String comment) {
        doc.setApprovedBy(HrAudit.nickName());
        doc.setApprovedTime(LocalDateTime.now());
        doc.setApprovalComment(comment);
    }

    private void transitionTo(HrAttRequest doc, String next) {
        doc.setApprovalStatus(next);
        doc.setUpdateBy(HrAudit.userIdStr());
        doc.setUpdateTime(LocalDateTime.now());
        requireSaved(attRequestRepository.updateById(doc));
    }

    private void requireTransition(HrAttRequest doc, String action, String requiredStatus) {
        if (!requiredStatus.equals(doc.getApprovalStatus())) {
            throw new ServiceException(transitionMsg(doc.getApprovalStatus(), action));
        }
    }

    /** 前端 docTransition 抛错文案同口径 */
    private String transitionMsg(String status, String action) {
        return "单据状态 " + status + " 不允许操作 " + action;
    }

    private HrAttRequest requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("考勤单据 id 不能为空");
        }
        HrAttRequest doc = attRequestRepository.selectById(id);
        if (doc == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return doc;
    }

    private void requireSaved(int updated) {
        if (updated == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** 单据 → 纯规则视图（附件 JSON 解析为 hasAttachments，创建/修改时已校验格式，解析失败视为无附件） */
    private RequestDoc viewOf(HrAttRequest doc) {
        return new RequestDoc(doc.getKind(), fmt(doc.getStartTime()), fmt(doc.getEndTime()),
                doc.getReason(), hasAttachments(doc.getAttachments()));
    }

    private boolean hasAttachments(String attachmentsJson) {
        if (StringUtils.isBlank(attachmentsJson)) {
            return false;
        }
        try {
            List<Object> items = JsonUtils.parseArray(attachmentsJson, Object.class);
            return items != null && !items.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private static String dateOf(LocalDateTime datetime) {
        return datetime == null ? null : datetime.toLocalDate().toString();
    }

    private static String fmt(LocalDateTime datetime) {
        return datetime == null ? null : datetime.format(DATETIME);
    }

    /** 中文提示天数展示：round2 后去尾零（AttendanceRules.fmt 同口径） */
    private static String fmt(double n) {
        return BigDecimal.valueOf(round2(n)).stripTrailingZeros().toPlainString();
    }

    private static double nz(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }

    private static double round2(double n) {
        return Math.round(n * 100) / 100.0;
    }
}
