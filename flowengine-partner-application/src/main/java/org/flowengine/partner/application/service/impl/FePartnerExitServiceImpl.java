package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerExitApproveCmd;
import org.flowengine.partner.application.cmd.PartnerExitCancelCmd;
import org.flowengine.partner.application.cmd.PartnerExitCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerExitCreateCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryHandleCmd;
import org.flowengine.partner.application.cmd.PartnerSuccessorCmd;
import org.flowengine.partner.application.dto.PartnerExitCheckItem;
import org.flowengine.partner.application.service.FePartnerExitService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.application.support.SettlementCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerSuccessorPlan;
import org.flowengine.partner.domain.entity.PartnerQbrItem;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerExitStatusEnum;
import org.flowengine.partner.domain.enums.PartnerExitTypeEnum;
import org.flowengine.partner.domain.enums.PartnerRecoveryStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRecoveryTypeEnum;
import org.flowengine.partner.domain.enums.PartnerRetainStrategyEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.enums.PartnerSuccessorCategoryEnum;
import org.flowengine.partner.domain.enums.PartnerSuccessorStatusEnum;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;
import org.flowengine.partner.domain.query.FePartnerSuccessorPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerExitCaseRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.flowengine.partner.domain.repository.FePartnerInvoiceRepository;
import org.flowengine.partner.domain.repository.FePartnerPaymentPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.flowengine.partner.domain.repository.FePartnerPurchaseOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerQbrReviewRepository;
import org.flowengine.partner.domain.repository.FePartnerRecoveryItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerSuccessorPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 退出流程族应用服务实现（契约 05 卷 §5.8 / 附录 A.100.17，真源 demo/exit.ts + governance.ts exitChecklist）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。三资源一个族服务（audit/商机族先例），
 * 另注入 partner/changeLog + 8 个清单源端口做跨域聚合与完成退出副作用。业务规则逐条复刻 demo：
 * 案件状态机（draft→checklist→approved→executing→completed，draft/checklist/approved 可 cancelled）、
 * 查重门禁（同伙伴进行中案件不可重复发起）、审批人≠发起人 + 意见必填 + 清单阻塞门禁、
 * 承接方 qualified 且≠退出方 + 份额合计≤1（SHARE_FULL=0.999）、回收全结清 + 承接全覆盖才可完成、
 * 完成退出落地 retainStatusMap（archive→exited/blacklist→blacklisted/reactivate→frozen，mirror setPartnerStatus）。</p>
 *
 * <p>与 demo 的后端口径差异（均记录 §5.13）：编号前缀+年份+完整雪花（demo 年份序号尾 4 位仅演示态会碰撞）；
 * 类型/保留策略/承接分类/回收类型按附录必填枚举校验；前置清单 7 项 partner 级跨域聚合（order 不套 demo 交付日期过滤、
 * invoice 按 !=paid 而非 demo !=matched、KYB P3 暂缓计 0）；未回收资产不做第 8 项而在 complete 门禁强制；
 * 补全 recover/write-off/remove 三 demo 动作端点；读面补充三 list（exit 无 owner 列不做三档收敛）。</p>
 */
@Slf4j
@Service("partnerExitService")
@RequiredArgsConstructor
public class FePartnerExitServiceImpl implements FePartnerExitService {

    private final FePartnerExitCaseRepository exitCaseRepository;
    private final FePartnerSuccessorPlanRepository successorPlanRepository;
    private final FePartnerRecoveryItemRepository recoveryItemRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerChangeLogRepository changeLogRepository;
    private final FePartnerPurchaseOrderRepository purchaseOrderRepository;
    private final FePartnerInvoiceRepository invoiceRepository;
    private final FePartnerPaymentPlanRepository paymentPlanRepository;
    private final FePartnerIncentiveAccrualRepository incentiveAccrualRepository;
    private final FePartnerPriceProtectionRepository priceProtectionRepository;
    private final FePartnerSensitiveChangeRepository sensitiveChangeRepository;
    private final FePartnerReviewPlanRepository reviewPlanRepository;
    private final FePartnerQbrReviewRepository qbrReviewRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String ROLE_STATUS_SUSPENDED = "suspended";
    /** 承接比例合计容差（demo SHARE_FULL）：浮点累计到 1 即视为全覆盖 */
    private static final BigDecimal SHARE_FULL = new BigDecimal("0.999");
    /** 承接比例合计上限容差（demo 1 + 1e-9） */
    private static final BigDecimal SHARE_TOTAL_EPS = new BigDecimal("1.000000001");
    /** 在途未交付采购订单状态（契约「在途订单」无日期限定，逾期未交付更应阻塞，不套 demo deliveryDate>=today 过滤） */
    private static final Set<String> IN_TRANSIT_ORDER_STATUSES = Set.of("confirmed", "producing", "shipped", "partial_received");

    /** JSON 文本列解析器：roles / qbr items 对象数组统一经它解析，解析失败按空数组兜底 */
    private static final ObjectMapper JSON = new ObjectMapper();

    // ==================== 列表（读面补充） ====================

    @Override
    public PageResult<FePartnerExitCase> pageCase(int pageNum, int pageSize, FePartnerExitCaseQuery query) {
        return exitCaseRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FePartnerExitCaseQuery() : query);
    }

    @Override
    public PageResult<FePartnerSuccessorPlan> pageSuccessor(int pageNum, int pageSize, FePartnerSuccessorPlanQuery query) {
        return successorPlanRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FePartnerSuccessorPlanQuery() : query);
    }

    @Override
    public PageResult<FePartnerRecoveryItem> pageRecovery(int pageNum, int pageSize, FePartnerRecoveryItemQuery query) {
        return recoveryItemRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FePartnerRecoveryItemQuery() : query);
    }

    // ==================== 退出案件 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCase(PartnerExitCreateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("退出发起信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            issues.add("请选择伙伴");
        }
        if (!PartnerExitTypeEnum.isValid(cmd.getType())) {
            issues.add("请选择退出类型");
        }
        if (isBlank(cmd.getReason())) {
            issues.add("请填写退出原因");
        }
        if (isBlank(cmd.getInitiator())) {
            issues.add("请填写发起人");
        }
        if (!PartnerRetainStrategyEnum.isValid(cmd.getRetainStrategy())) {
            issues.add("请选择关系保留策略");
        }
        if (cmd.getPartnerId() != null) {
            exitCaseRepository.selectByPartnerId(cmd.getPartnerId()).stream()
                    .filter(c -> isActiveStatus(c.getStatus()))
                    .findFirst()
                    .ifPresent(active -> issues.add("该伙伴已有进行中的退出案件（" + active.getExitNo() + "），不可重复发起"));
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("退出发起被拦截：" + String.join("；", issues));
        }
        FePartnerExitCase entity = new FePartnerExitCase()
                .setExitNo("EX-" + PortalTradeCalc.today().getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setType(cmd.getType())
                .setReason(cmd.getReason().trim())
                .setStatus(PartnerExitStatusEnum.DRAFT.getCode())
                .setInitiator(cmd.getInitiator().trim())
                .setInitiatedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()))
                .setRetainStrategy(cmd.getRetainStrategy())
                .setVersion(1);
        stampCreate(entity);
        return exitCaseRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitCase(Long id) {
        FePartnerExitCase c = requireCase(id);
        if (!PartnerExitStatusEnum.DRAFT.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有草稿状态的案件可以提交核查");
        }
        c.setStatus(PartnerExitStatusEnum.CHECKLIST.getCode());
        stampUpdate(c);
        if (exitCaseRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        long blocked = buildChecklist(c.getPartnerId()).stream()
                .filter(i -> Boolean.TRUE.equals(i.getBlocked())).count();
        return blocked > 0
                ? "案件 " + c.getExitNo() + " 已进入清单核查：" + blocked + " 项阻塞未清零，暂不可批准"
                : "案件 " + c.getExitNo() + " 已进入清单核查：前置清单全部通过，可提交审批";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approveCase(Long id, PartnerExitApproveCmd cmd) {
        FePartnerExitCase c = requireCase(id);
        if (!PartnerExitStatusEnum.CHECKLIST.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有清单核查中的案件可以审批");
        }
        if (cmd == null) {
            throw new ServiceException("审批信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getApprover())) {
            issues.add("请填写审批人");
        } else if (cmd.getApprover().trim().equals(c.getInitiator())) {
            issues.add("审批人不能与发起人相同（不相容职务分离）");
        }
        if (isBlank(cmd.getOpinion())) {
            issues.add("请填写审批意见");
        }
        List<PartnerExitCheckItem> blocked = buildChecklist(c.getPartnerId()).stream()
                .filter(i -> Boolean.TRUE.equals(i.getBlocked())).collect(Collectors.toList());
        if (!blocked.isEmpty()) {
            issues.add("前置清单未清零：" + blocked.stream().map(PartnerExitCheckItem::getLabel)
                    .collect(Collectors.joining("、")) + "（阻塞项未清零禁止退出）");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("退出审批被拦截：" + String.join("；", issues));
        }
        c.setStatus(PartnerExitStatusEnum.APPROVED.getCode());
        c.setApprover(cmd.getApprover().trim());
        c.setOpinion(cmd.getOpinion().trim());
        c.setApprovedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (exitCaseRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelCase(Long id, PartnerExitCancelCmd cmd) {
        FePartnerExitCase c = requireCase(id);
        if (!PartnerExitStatusEnum.DRAFT.getCode().equals(c.getStatus())
                && !PartnerExitStatusEnum.CHECKLIST.getCode().equals(c.getStatus())
                && !PartnerExitStatusEnum.APPROVED.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有草稿 / 清单核查 / 已批准阶段的案件可以取消");
        }
        if (cmd == null) {
            throw new ServiceException("取消信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getOperator())) {
            issues.add("请填写操作人");
        }
        if (isBlank(cmd.getReason())) {
            issues.add("请填写取消原因");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("取消被拦截：" + String.join("；", issues));
        }
        c.setStatus(PartnerExitStatusEnum.CANCELLED.getCode());
        c.setCancelledAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        c.setCancelOperator(cmd.getOperator().trim());
        c.setCancelReason(cmd.getReason().trim());
        stampUpdate(c);
        if (exitCaseRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startCase(Long id) {
        FePartnerExitCase c = requireCase(id);
        if (!PartnerExitStatusEnum.APPROVED.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有已批准的案件可以启动执行");
        }
        c.setStatus(PartnerExitStatusEnum.EXECUTING.getCode());
        c.setStartedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (exitCaseRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeCase(Long id, PartnerExitCompleteCmd cmd) {
        FePartnerExitCase c = requireCase(id);
        if (!PartnerExitStatusEnum.EXECUTING.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有执行中的案件可以完成退出");
        }
        if (cmd == null) {
            throw new ServiceException("完成信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getOperator())) {
            issues.add("请填写经办人");
        }
        if (isBlank(cmd.getNote())) {
            issues.add("请填写退出完成说明");
        }
        issues.addAll(completeGateErrors(c));
        if (!issues.isEmpty()) {
            throw new ServiceException("完成退出被拦截：" + String.join("；", issues));
        }
        c.setStatus(PartnerExitStatusEnum.COMPLETED.getCode());
        c.setCompletedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        c.setCompleteNote(cmd.getNote().trim());
        stampUpdate(c);
        if (exitCaseRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        applyRetainStrategy(c);
    }

    @Override
    public List<PartnerExitCheckItem> checklist(Long id) {
        FePartnerExitCase c = requireCase(id);
        return buildChecklist(c.getPartnerId());
    }

    // ==================== 承接方案 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSuccessor(PartnerSuccessorCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("承接方案信息不能为空");
        }
        FePartnerExitCase c = cmd.getExitId() == null ? null : exitCaseRepository.selectById(cmd.getExitId());
        if (c == null || !isApprovedOrExecuting(c.getStatus())) {
            throw new ServiceException("只有已批准 / 执行中的案件可以制定承接方案");
        }
        List<String> issues = new ArrayList<>();
        FePartner successor = cmd.getSuccessorId() == null ? null : partnerRepository.selectById(cmd.getSuccessorId());
        if (cmd.getSuccessorId() == null) {
            issues.add("请选择承接方伙伴");
        } else if (successor == null) {
            issues.add("承接方伙伴不存在");
        } else if (cmd.getSuccessorId().equals(c.getPartnerId())) {
            issues.add("承接方不能是退出方自身");
        } else if (!PartnerStatusEnum.QUALIFIED.getCode().equals(successor.getStatus())) {
            issues.add("承接方「" + successor.getShortName() + "」非合格状态（" + successor.getStatus() + "），不可承接");
        }
        if (!PartnerSuccessorCategoryEnum.isValid(cmd.getCategory())) {
            issues.add("请选择承接分类");
        }
        boolean shareValid = cmd.getShare() != null && cmd.getShare().compareTo(BigDecimal.ZERO) > 0
                && cmd.getShare().compareTo(BigDecimal.ONE) <= 0;
        if (!shareValid) {
            issues.add("承接比例须在 0–100% 之间");
        }
        BigDecimal currentShare = successorShareOf(c.getId(), false);
        if (shareValid) {
            BigDecimal total = currentShare.add(cmd.getShare());
            if (total.compareTo(SHARE_TOTAL_EPS) > 0) {
                issues.add("承接比例合计将达 " + pct(total) + "%，超过 100%（当前已占 " + pct(currentShare) + "%）");
            }
        }
        if (isBlank(cmd.getNote())) {
            issues.add("请填写承接说明");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("承接方案被拦截：" + String.join("；", issues));
        }
        FePartnerSuccessorPlan entity = new FePartnerSuccessorPlan()
                .setExitId(c.getId())
                .setPartnerId(c.getPartnerId())
                .setSuccessorId(cmd.getSuccessorId())
                .setCategory(cmd.getCategory())
                .setShare(cmd.getShare())
                .setStatus(PartnerSuccessorStatusEnum.PROPOSED.getCode())
                .setNote(cmd.getNote().trim())
                .setCreatedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()))
                .setVersion(1);
        stampCreate(entity);
        return successorPlanRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmSuccessor(Long id) {
        FePartnerSuccessorPlan s = successorPlanRepository.selectById(id);
        FePartnerExitCase c = s == null ? null : exitCaseRepository.selectById(s.getExitId());
        if (s == null || !PartnerSuccessorStatusEnum.PROPOSED.getCode().equals(s.getStatus())
                || c == null || !isApprovedOrExecuting(c.getStatus())) {
            throw new ServiceException("只有待确认的承接方案可以确认");
        }
        s.setStatus(PartnerSuccessorStatusEnum.CONFIRMED.getCode());
        s.setConfirmedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(s);
        if (successorPlanRepository.update(s) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateSuccessor(Long id) {
        FePartnerSuccessorPlan s = successorPlanRepository.selectById(id);
        FePartnerExitCase c = s == null ? null : exitCaseRepository.selectById(s.getExitId());
        if (s == null || !PartnerSuccessorStatusEnum.CONFIRMED.getCode().equals(s.getStatus())
                || c == null || !PartnerExitStatusEnum.EXECUTING.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有执行中案件的已确认方案可以生效");
        }
        s.setStatus(PartnerSuccessorStatusEnum.ACTIVE.getCode());
        stampUpdate(s);
        if (successorPlanRepository.update(s) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeSuccessor(Long id) {
        FePartnerSuccessorPlan s = successorPlanRepository.selectById(id);
        if (s == null || !PartnerSuccessorStatusEnum.PROPOSED.getCode().equals(s.getStatus())) {
            throw new ServiceException("只有待确认的承接方案可以移除");
        }
        if (successorPlanRepository.deleteByIds(List.of(id)) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 资产回收 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRecovery(PartnerRecoveryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("回收项信息不能为空");
        }
        FePartnerExitCase c = cmd.getExitId() == null ? null : exitCaseRepository.selectById(cmd.getExitId());
        if (c == null || !isApprovedOrExecuting(c.getStatus())) {
            throw new ServiceException("只有已批准 / 执行中的案件可以登记回收项");
        }
        List<String> issues = new ArrayList<>();
        if (!PartnerRecoveryTypeEnum.isValid(cmd.getType())) {
            issues.add("请选择回收类型");
        }
        if (isBlank(cmd.getName())) {
            issues.add("请填写回收项名称");
        }
        if (cmd.getQuantity() == null || cmd.getQuantity() <= 0) {
            issues.add("数量须为正整数");
        }
        if (cmd.getAmount() == null || cmd.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            issues.add("金额不能为负");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("回收登记被拦截：" + String.join("；", issues));
        }
        FePartnerRecoveryItem entity = new FePartnerRecoveryItem()
                .setExitId(c.getId())
                .setPartnerId(c.getPartnerId())
                .setType(cmd.getType())
                .setName(cmd.getName().trim())
                .setQuantity(cmd.getQuantity())
                .setAmount(cmd.getAmount())
                .setStatus(PartnerRecoveryStatusEnum.PENDING.getCode())
                .setNote(isBlank(cmd.getNote()) ? null : cmd.getNote().trim())
                .setVersion(1);
        stampCreate(entity);
        return recoveryItemRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleRecovery(Long id, PartnerRecoveryHandleCmd cmd) {
        FePartnerRecoveryItem r = recoveryItemRepository.selectById(id);
        if (r == null || !PartnerRecoveryStatusEnum.PENDING.getCode().equals(r.getStatus())) {
            throw new ServiceException("只有待回收的回收项可以启动回收");
        }
        if (cmd == null || isBlank(cmd.getHandler())) {
            throw new ServiceException("启动回收被拦截：请填写回收负责人");
        }
        r.setStatus(PartnerRecoveryStatusEnum.PROCESSING.getCode());
        r.setHandler(cmd.getHandler().trim());
        if (!isBlank(cmd.getNote())) {
            r.setNote(cmd.getNote().trim());
        }
        stampUpdate(r);
        if (recoveryItemRepository.update(r) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recoverItem(Long id, PartnerRecoveryHandleCmd cmd) {
        FePartnerRecoveryItem r = recoveryItemRepository.selectById(id);
        if (r == null || !PartnerRecoveryStatusEnum.PROCESSING.getCode().equals(r.getStatus())) {
            throw new ServiceException("只有回收中的回收项可以确认回收");
        }
        if (cmd == null) {
            throw new ServiceException("回收确认信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getHandler())) {
            issues.add("请填写回收负责人");
        }
        if (isBlank(cmd.getNote())) {
            issues.add("请填写回收说明（凭证 / 去向）");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("回收确认被拦截：" + String.join("；", issues));
        }
        r.setStatus(PartnerRecoveryStatusEnum.RECOVERED.getCode());
        r.setHandler(cmd.getHandler().trim());
        r.setNote(cmd.getNote().trim());
        r.setSettledAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(r);
        if (recoveryItemRepository.update(r) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void writeOffItem(Long id, PartnerRecoveryHandleCmd cmd) {
        FePartnerRecoveryItem r = recoveryItemRepository.selectById(id);
        if (r == null || (!PartnerRecoveryStatusEnum.PENDING.getCode().equals(r.getStatus())
                && !PartnerRecoveryStatusEnum.PROCESSING.getCode().equals(r.getStatus()))) {
            throw new ServiceException("只有待回收 / 回收中的回收项可以核销");
        }
        if (cmd == null) {
            throw new ServiceException("核销信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getHandler())) {
            issues.add("请填写核销经办人");
        }
        if (isBlank(cmd.getNote())) {
            issues.add("请填写核销原因（损耗 / 折价 / 灭失依据）");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("核销被拦截：" + String.join("；", issues));
        }
        r.setStatus(PartnerRecoveryStatusEnum.WRITTEN_OFF.getCode());
        r.setHandler(cmd.getHandler().trim());
        r.setNote(cmd.getNote().trim());
        r.setSettledAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(r);
        if (recoveryItemRepository.update(r) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 完成退出门禁与关系保留副作用 ====================

    /** 完成退出门禁（demo completeGateErrors）：回收项须全部结清；承接方案有则须全确认且全覆盖（无方案不阻塞，与 demo 一致） */
    private List<String> completeGateErrors(FePartnerExitCase c) {
        List<String> errors = new ArrayList<>();
        List<FePartnerRecoveryItem> unsettled = recoveryItemRepository.selectByExitId(c.getId()).stream()
                .filter(r -> !isRecoverySettled(r.getStatus())).collect(Collectors.toList());
        if (!unsettled.isEmpty()) {
            errors.add("存在 " + unsettled.size() + " 项未结清回收项（"
                    + unsettled.stream().map(FePartnerRecoveryItem::getName).collect(Collectors.joining("、"))
                    + "），须全部回收或核销");
        }
        List<FePartnerSuccessorPlan> plans = successorPlanRepository.selectByExitId(c.getId());
        if (!plans.isEmpty()) {
            long unconfirmed = plans.stream()
                    .filter(p -> PartnerSuccessorStatusEnum.PROPOSED.getCode().equals(p.getStatus())).count();
            if (unconfirmed > 0) {
                errors.add("存在 " + unconfirmed + " 条承接方案未确认");
            } else {
                BigDecimal share = successorShareOf(c.getId(), true);
                if (share.compareTo(SHARE_FULL) < 0) {
                    errors.add("承接比例合计 " + pct(share) + "%，须全覆盖（合计 100%）");
                }
            }
        }
        return errors;
    }

    /**
     * 完成退出落地关系保留策略（mirror demo setPartnerStatus）：系统动作直接置位，不走 STATUS_FLOW 校验。
     * archive→exited（角色不动）/ blacklist→blacklisted / reactivate→frozen（后两者角色全 suspended）；写变更流水。
     */
    private void applyRetainStrategy(FePartnerExitCase c) {
        FePartner partner = partnerRepository.selectById(c.getPartnerId());
        if (partner == null) {
            return;
        }
        PartnerRetainStrategyEnum strategy = PartnerRetainStrategyEnum.of(c.getRetainStrategy());
        String target = strategy == null ? null : strategy.targetStatusCode();
        if (target == null) {
            return;
        }
        String from = partner.getStatus();
        partner.setStatus(target);
        if (PartnerStatusEnum.FROZEN.getCode().equals(target) || PartnerStatusEnum.BLACKLISTED.getCode().equals(target)) {
            List<PartnerRoleItem> roles = readRoles(partner.getRoles());
            for (PartnerRoleItem item : roles) {
                if (item != null) {
                    item.setStatus(ROLE_STATUS_SUSPENDED);
                }
            }
            partner.setRoles(JSON.writeValueAsString(roles));
        }
        partner.setUpdateBy(PartnerAudit.username());
        partner.setUpdateTime(LocalDateTime.now());
        if (partnerRepository.update(partner) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        String retainLabel = PartnerRetainStrategyEnum.labelOf(c.getRetainStrategy());
        changeLogRepository.insert(PartnerChangeLogs.of(c.getPartnerId(), "状态", "生命周期", from,
                target + "（退出案件 " + c.getExitNo() + " 完成：" + retainLabel + "）", null));
    }

    // ==================== 退出前置清单（7 项 partner 级跨域聚合，后端算） ====================

    private List<PartnerExitCheckItem> buildChecklist(Long partnerId) {
        List<PartnerExitCheckItem> items = new ArrayList<>();

        // ① 在途采购订单（契约「在途订单」无日期限定，不套 demo deliveryDate>=today 过滤）
        List<FePartnerPurchaseOrder> transit = purchaseOrderRepository
                .page(1, MAX_PAGE_SIZE, null, null, null, partnerId, null, null, null, null).getRows().stream()
                .filter(o -> IN_TRANSIT_ORDER_STATUSES.contains(o.getStatus())).collect(Collectors.toList());
        BigDecimal transitAmount = transit.stream()
                .map(o -> o.getTotalAmount() == null ? BigDecimal.ZERO : o.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        items.add(new PartnerExitCheckItem().setCode("order").setLabel("在途采购订单")
                .setBlocked(!transit.isEmpty())
                .setDetail(transit.isEmpty() ? "无在途未交付订单"
                        : transit.size() + " 笔在途未交付订单，合计 " + money2(transitAmount) + " 万（"
                        + transit.stream().map(FePartnerPurchaseOrder::getPoNo).collect(Collectors.joining("、")) + "）"));

        // ② 未结发票与付款计划（invoice 按 !=paid 而非 demo !=matched；金额复用 SettlementCalc.amountWithTax）
        List<FePartnerInvoice> openInvoices = invoiceRepository
                .page(1, MAX_PAGE_SIZE, null, null, null, partnerId, null, null, null, null).getRows().stream()
                .filter(i -> !"paid".equals(i.getStatus())).collect(Collectors.toList());
        List<FePartnerPaymentPlan> openPayments = paymentPlanRepository
                .page(1, MAX_PAGE_SIZE, null, null, null, partnerId, null, null, null, null).getRows().stream()
                .filter(p -> !"paid".equals(p.getStatus())).collect(Collectors.toList());
        BigDecimal invoiceAmount = openInvoices.stream().map(SettlementCalc::amountWithTax)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .add(openPayments.stream().map(p -> p.getAmount() == null ? BigDecimal.ZERO : p.getAmount())
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
        boolean invoiceBlocked = !openInvoices.isEmpty() || !openPayments.isEmpty();
        items.add(new PartnerExitCheckItem().setCode("invoice").setLabel("未结发票与付款计划")
                .setBlocked(invoiceBlocked)
                .setDetail(invoiceBlocked
                        ? "未结发票 " + openInvoices.size() + " 笔、未付付款计划 " + openPayments.size() + " 笔，合计 "
                        + money2(invoiceAmount) + " 万"
                        : "发票与付款计划均已结清"));

        // ③ 未核销返利 / MDF 余额（已计提/已确认未兑付激励 + 已批准/已提交价格保护，按金额>0 阻塞）
        List<FePartnerIncentiveAccrual> openAccruals = incentiveAccrualRepository.selectByPartnerId(partnerId).stream()
                .filter(a -> "accrued".equals(a.getPayoutStatus()) || "confirmed".equals(a.getPayoutStatus()))
                .collect(Collectors.toList());
        BigDecimal accrualAmount = openAccruals.stream()
                .map(a -> a.getAccrualAmount() == null ? BigDecimal.ZERO : a.getAccrualAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<FePartnerPriceProtection> openProtection = priceProtectionRepository
                .selectPage(1, MAX_PAGE_SIZE, new FePartnerPriceProtectionQuery().setPartnerId(partnerId)).getRows().stream()
                .filter(p -> "approved".equals(p.getStatus()) || "submitted".equals(p.getStatus()))
                .collect(Collectors.toList());
        BigDecimal protectionAmount = openProtection.stream()
                .map(p -> p.getDiffAmount() == null ? BigDecimal.ZERO : p.getDiffAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean incentiveBlocked = accrualAmount.compareTo(BigDecimal.ZERO) > 0 || protectionAmount.compareTo(BigDecimal.ZERO) > 0;
        items.add(new PartnerExitCheckItem().setCode("incentive").setLabel("未核销返利 / MDF 余额")
                .setBlocked(incentiveBlocked)
                .setDetail(incentiveBlocked
                        ? "未兑付激励 " + money2(accrualAmount) + " 万（含价格保护 " + money2(protectionAmount) + " 万），共 "
                        + (openAccruals.size() + openProtection.size()) + " 笔待结清"
                        : "激励台账无未兑现余额"));

        // ④ 敏感信息变更复核（待复核账户/税号变更）
        long pendingSensitive = sensitiveChangeRepository.selectByPartnerIds(List.of(partnerId)).stream()
                .filter(s -> "pending".equals(s.getStatus())).count();
        items.add(new PartnerExitCheckItem().setCode("sensitive").setLabel("敏感信息变更复核")
                .setBlocked(pendingSensitive > 0)
                .setDetail(pendingSensitive > 0 ? "存在 " + pendingSensitive + " 条待复核的账户/税号变更" : "无待复核变更"));

        // ⑤ 复审完成情况（逾期复审）
        long overdueReview = reviewPlanRepository.selectByPartnerId(partnerId).stream()
                .filter(r -> "overdue".equals(r.getStatus())).count();
        items.add(new PartnerExitCheckItem().setCode("review").setLabel("复审完成情况")
                .setBlocked(overdueReview > 0)
                .setDetail(overdueReview > 0 ? "存在 " + overdueReview + " 项逾期复审" : "复审均已完成"));

        // ⑥ 外部核验风险（KYB P3 暂缓计 0，沿用 01 卷 health/riskOf 约定）
        items.add(new PartnerExitCheckItem().setCode("kyb").setLabel("外部核验风险")
                .setBlocked(false).setDetail("核验无异常"));

        // ⑦ QBR 改进项闭环（open + doing 都算未闭环，与 demo unclosedQbrItems 同口径）
        long openQbr = qbrReviewRepository.selectByPartnerId(partnerId).stream()
                .flatMap(q -> readQbrItems(q.getItems()).stream())
                .filter(i -> "open".equals(i.getStatus()) || "doing".equals(i.getStatus())).count();
        items.add(new PartnerExitCheckItem().setCode("qbr").setLabel("QBR 改进项闭环")
                .setBlocked(openQbr > 0)
                .setDetail(openQbr > 0 ? "存在 " + openQbr + " 项未闭环改进项" : "改进项均已闭环"));

        return items;
    }

    // ==================== 内部工具 ====================

    private FePartnerExitCase requireCase(Long id) {
        FePartnerExitCase c = id == null ? null : exitCaseRepository.selectById(id);
        if (c == null) {
            throw new ServiceException("退出案件不存在");
        }
        return c;
    }

    private static boolean isActiveStatus(String status) {
        PartnerExitStatusEnum item = PartnerExitStatusEnum.of(status);
        return item != null && item.isActive();
    }

    private static boolean isApprovedOrExecuting(String status) {
        return PartnerExitStatusEnum.APPROVED.getCode().equals(status)
                || PartnerExitStatusEnum.EXECUTING.getCode().equals(status);
    }

    private static boolean isRecoverySettled(String status) {
        PartnerRecoveryStatusEnum item = PartnerRecoveryStatusEnum.of(status);
        return item != null && item.isSettled();
    }

    /** 承接比例合计；onlyEffective=true 只算已确认/生效（完成退出全覆盖门禁口径），false 含待确认（新增合计上限口径） */
    private BigDecimal successorShareOf(Long exitId, boolean onlyEffective) {
        return successorPlanRepository.selectByExitId(exitId).stream()
                .filter(s -> !onlyEffective || !PartnerSuccessorStatusEnum.PROPOSED.getCode().equals(s.getStatus()))
                .map(s -> s.getShare() == null ? BigDecimal.ZERO : s.getShare())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 主档 roles JSON 解析：空白/解析失败按空角色处理（脏数据不阻断动作路径，与主档服务同口径） */
    private List<PartnerRoleItem> readRoles(String rolesJson) {
        if (isBlank(rolesJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerRoleItem[] items = JSON.readValue(rolesJson, PartnerRoleItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("roles JSON 解析失败，按空角色处理：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** QBR 改进项 JSON 解析：空白/解析失败按空数组处理 */
    private List<PartnerQbrItem> readQbrItems(String itemsJson) {
        if (isBlank(itemsJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerQbrItem[] items = JSON.readValue(itemsJson, PartnerQbrItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("QBR items JSON 解析失败，按空数组处理：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 金额万元保留 2 位（demo toFixed(2)） */
    private static String money2(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** 比率转百分比整数（demo (x*100).toFixed(0)） */
    private static String pct(BigDecimal ratio) {
        return (ratio == null ? BigDecimal.ZERO : ratio).multiply(BigDecimal.valueOf(100))
                .setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private void stampCreate(FePartnerExitCase x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerSuccessorPlan x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerRecoveryItem x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerExitCase x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSuccessorPlan x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerRecoveryItem x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }
}