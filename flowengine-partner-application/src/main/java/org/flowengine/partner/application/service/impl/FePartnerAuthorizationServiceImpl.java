package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerAuthReasonCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalReviewCmd;
import org.flowengine.partner.application.cmd.PartnerAuthorizationCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderSettleCmd;
import org.flowengine.partner.application.dto.PartnerAuthHealthDTO;
import org.flowengine.partner.application.service.FePartnerAuthorizationService;
import org.flowengine.partner.application.support.AuthorizationCalc;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.enums.PartnerAuthGradeEnum;
import org.flowengine.partner.domain.enums.PartnerAuthStatusEnum;
import org.flowengine.partner.domain.enums.PartnerCreditStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRenewalStatusEnum;
import org.flowengine.partner.domain.enums.PartnerSettleStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthRenewalRepository;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerChannelOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerCreditRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 经销授权应用服务实现（契约 03 卷 §3.2 专项族 authorization）。
 * 20261116-chenweihua：只注入 Repository 端口；demo/authorization.ts 守卫序与文案逐字复刻。
 *
 * <p><b>归属</b>：父伙伴 owner 档子资源——列表经 {@link PartnerSubResourceScope} 收敛，
 * 单条操作加载父伙伴后 {@link PartnerScopeGuard#assertScope}。
 *
 * <p><b>同名消解</b>（00 卷 §12.3）：本专项族承接全部 /partner/authorization/* 路径，
 * list 返回附录 A.100.5 完整形（regions/lines 数组 + partnerName），A.32 桥接投影不单独建表。
 *
 * <p><b>create 副作用</b>：授信额度同时进 credit 台账（按 partner_id upsert，
 * limit=该伙伴全部 active 授权 creditLimit 之和含新行；存量行保留 used/terms/status）。
 * 台账 limit 是新建时点快照：后续状态动作不回写（demo 无此语义）；
 * 04 卷配额占用校验按契约 §3.5 用「全部生效授权 creditLimit 之和」实时计算，不依赖台账 limit。
 *
 * <p><b>动作 version 口径</b>：加载存量实体→改业务字段→stampUpdate→repository.update，
 * 实体保留加载时 version，由 MyBatis-Plus @Version 自动 bump；update==0 一律乐观锁冲突文案。
 * 业务 updatedBy/updatedAt 取当前登录人展示名（demo 硬编码人名一律替换）。
 */
@Slf4j
@Service("partnerAuthorizationService")
@RequiredArgsConstructor
public class FePartnerAuthorizationServiceImpl implements FePartnerAuthorizationService {

    private final FePartnerAuthorizationRepository authorizationRepository;
    private final FePartnerAuthRenewalRepository renewalRepository;
    private final FePartnerChannelOrderRepository channelOrderRepository;
    private final FePartnerCreditRepository creditRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "授权记录不存在";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_COMPACT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String DEFAULT_TERMS = "月结30";

    // ==================== 通用 CRUD ====================

    @Override
    public PageResult<FePartnerAuthorization> page(int pageNum, int pageSize, FePartnerAuthorizationQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerAuthorizationQuery effective = query == null ? new FePartnerAuthorizationQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        PageResult<FePartnerAuthorization> result =
                authorizationRepository.selectPage(num, size, effective, scopePartnerIds);
        fillPartnerNames(result.getRows());
        return result;
    }

    @Override
    public FePartnerAuthorization detail(Long id) {
        FePartnerAuthorization exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        fillPartnerNames(List.of(exist));
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerAuthorizationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("授权信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请先选择伙伴");
        }
        FePartner parent = partnerRepository.selectById(cmd.getPartnerId());
        if (parent == null) {
            throw new ServiceException("请先选择伙伴");
        }
        PartnerScopeGuard.assertScope(parent);
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(parent.getStatus())) {
            throw new ServiceException("只有「合格」状态的伙伴可以新建授权（当前主档状态不允许）");
        }
        List<String> regions = normalizeItems(cmd.getRegions());
        List<String> lines = normalizeItems(cmd.getLines());
        if (regions.isEmpty() || lines.isEmpty()) {
            throw new ServiceException("授权区域与产品线至少各选一项");
        }
        validatePeriod(cmd.getValidFrom(), cmd.getValidTo());
        validateCreditLimit(cmd.getCreditLimit());
        validateGrade(cmd.getGrade());
        assertNoOverlap(cmd.getPartnerId(), regions, lines, null);

        String today = LocalDate.now().format(DATE);
        FePartnerAuthorization entity = new FePartnerAuthorization();
        entity.setAuthNo(nextAuthNo());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setGrade(cmd.getGrade());
        entity.setRegions(PartnerJsonText.writeStringList(regions));
        entity.setLines(PartnerJsonText.writeStringList(lines));
        entity.setValidFrom(cmd.getValidFrom());
        entity.setValidTo(cmd.getValidTo());
        entity.setCreditLimit(cmd.getCreditLimit());
        entity.setStatus(PartnerAuthStatusEnum.ACTIVE.getCode());
        entity.setUpdatedBy(displayName());
        entity.setUpdatedAt(today);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        stampCreate(entity);
        Long id = authorizationRepository.insert(entity);

        upsertCreditLedger(parent);
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerAuthorizationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("授权 id 不能为空");
        }
        FePartnerAuthorization exist = requireExists(cmd.getId());
        assertVersion(exist.getVersion(), cmd.getVersion());
        assertParentScope(exist.getPartnerId());

        // partnerId 不可变更，以存量为准
        List<String> regions = cmd.getRegions() == null
                ? PartnerJsonText.readStringList(exist.getRegions()) : normalizeItems(cmd.getRegions());
        List<String> lines = cmd.getLines() == null
                ? PartnerJsonText.readStringList(exist.getLines()) : normalizeItems(cmd.getLines());
        if (regions.isEmpty() || lines.isEmpty()) {
            throw new ServiceException("授权区域与产品线至少各选一项");
        }
        String validFrom = StringUtils.isNotBlank(cmd.getValidFrom()) ? cmd.getValidFrom() : exist.getValidFrom();
        String validTo = StringUtils.isNotBlank(cmd.getValidTo()) ? cmd.getValidTo() : exist.getValidTo();
        validatePeriod(validFrom, validTo);
        BigDecimal creditLimit = cmd.getCreditLimit() == null ? exist.getCreditLimit() : cmd.getCreditLimit();
        validateCreditLimit(creditLimit);
        String grade = cmd.getGrade() == null ? exist.getGrade() : cmd.getGrade();
        validateGrade(grade);
        assertNoOverlap(exist.getPartnerId(), regions, lines, exist.getId());

        exist.setGrade(grade);
        exist.setRegions(PartnerJsonText.writeStringList(regions));
        exist.setLines(PartnerJsonText.writeStringList(lines));
        exist.setValidFrom(validFrom);
        exist.setValidTo(validTo);
        exist.setCreditLimit(creditLimit);
        exist.setUpdatedBy(displayName());
        exist.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(exist);
        if (authorizationRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的授权");
        }
        for (Long id : ids) {
            FePartnerAuthorization exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        authorizationRepository.deleteByIds(ids);
    }

    // ==================== 续期 ====================

    @Override
    public List<FePartnerAuthRenewal> renewals(Long authId) {
        FePartnerAuthorization auth = requireExists(authId);
        assertParentScope(auth.getPartnerId());
        return renewalRepository.selectByAuthId(authId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String applyRenewal(PartnerAuthRenewalCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("续期申请信息不能为空");
        }
        if (cmd.getAuthId() == null) {
            throw new ServiceException("授权 id 不能为空");
        }
        FePartnerAuthorization auth = authorizationRepository.selectById(cmd.getAuthId());
        if (auth == null) {
            throw new ServiceException(NOT_FOUND);
        }
        assertParentScope(auth.getPartnerId());
        if (PartnerAuthStatusEnum.SUSPENDED.getCode().equals(auth.getStatus())) {
            throw new ServiceException("暂停中的授权不能申请续期，请先解除暂停");
        }
        if (PartnerAuthStatusEnum.TERMINATED.getCode().equals(auth.getStatus())) {
            throw new ServiceException("已终止的授权不能续期");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写续期原因，审批需要依据");
        }
        String today = LocalDate.now().format(DATE);
        String floor = auth.getValidTo().compareTo(today) >= 0 ? auth.getValidTo() : today;
        if (StringUtils.isBlank(cmd.getNewValidTo()) || cmd.getNewValidTo().compareTo(floor) <= 0) {
            throw new ServiceException("续期后的失效日必须晚于 " + floor);
        }
        if (renewalRepository.countPendingByAuthId(auth.getId()) > 0) {
            throw new ServiceException("该授权已有待审批的续期申请，请先处理完再提新单");
        }

        FePartnerAuthRenewal renewal = new FePartnerAuthRenewal();
        renewal.setAuthId(auth.getId());
        renewal.setOldValidTo(auth.getValidTo());
        renewal.setNewValidTo(cmd.getNewValidTo());
        renewal.setReason(cmd.getReason().trim());
        renewal.setApplicant(displayName());
        renewal.setAppliedAt(today);
        renewal.setStatus(PartnerRenewalStatusEnum.PENDING.getCode());
        renewal.setDelFlag(FLAG_OFF);
        renewal.setVersion(1);
        stampCreate(renewal);
        renewalRepository.insert(renewal);
        return "续期申请已提交，审批通过后才会延长有效期";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reviewRenewal(PartnerAuthRenewalReviewCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("续期审核信息不能为空");
        }
        if (cmd.getRenewalId() == null) {
            throw new ServiceException("续期申请 id 不能为空");
        }
        FePartnerAuthRenewal renewal = renewalRepository.selectById(cmd.getRenewalId());
        if (renewal == null) {
            throw new ServiceException("续期申请不存在");
        }
        FePartnerAuthorization auth = authorizationRepository.selectById(renewal.getAuthId());
        if (auth == null) {
            throw new ServiceException(NOT_FOUND);
        }
        assertParentScope(auth.getPartnerId());
        if (!PartnerRenewalStatusEnum.PENDING.getCode().equals(renewal.getStatus())) {
            throw new ServiceException("只有待审批的续期申请可以处理");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写审批意见，留痕不能为空");
        }
        String reviewer = StringUtils.isNotBlank(cmd.getReviewer()) ? cmd.getReviewer().trim() : displayName();
        if (reviewer.equals(renewal.getApplicant())) {
            throw new ServiceException("复核人不能与申请人相同");
        }
        boolean approved = Boolean.TRUE.equals(cmd.getApproved());
        String today = LocalDate.now().format(DATE);

        renewal.setStatus(approved ? PartnerRenewalStatusEnum.APPROVED.getCode()
                : PartnerRenewalStatusEnum.REJECTED.getCode());
        renewal.setReviewer(reviewer);
        renewal.setReviewedAt(today);
        renewal.setOpinion(cmd.getOpinion().trim());
        stampUpdate(renewal);
        if (renewalRepository.update(renewal) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (approved) {
            auth.setValidTo(renewal.getNewValidTo());
            auth.setStatus(PartnerAuthStatusEnum.ACTIVE.getCode());
            auth.setUpdatedBy(reviewer);
            auth.setUpdatedAt(today);
            stampUpdate(auth);
            if (authorizationRepository.update(auth) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            return "续期已通过，有效期已延长";
        }
        return "续期已驳回，授权保持原状";
    }

    // ==================== 状态动作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String suspend(PartnerAuthReasonCmd cmd) {
        FePartnerAuthorization auth = requireActionTarget(cmd);
        if (!PartnerAuthStatusEnum.ACTIVE.getCode().equals(auth.getStatus())) {
            throw new ServiceException("只有生效中的授权可以暂停");
        }
        if (cmd == null || StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写暂停原因，渠道需要知道依据");
        }
        auth.setStatus(PartnerAuthStatusEnum.SUSPENDED.getCode());
        auth.setSuspendReason(cmd.getReason().trim());
        stampBizUpdate(auth);
        if (authorizationRepository.update(auth) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "授权 " + auth.getAuthNo() + " 已暂停，期间下单将被拦截";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resume(PartnerAuthReasonCmd cmd) {
        FePartnerAuthorization auth = requireActionTarget(cmd);
        if (!PartnerAuthStatusEnum.SUSPENDED.getCode().equals(auth.getStatus())) {
            throw new ServiceException("只有暂停中的授权可以解除暂停");
        }
        boolean expired = auth.getValidTo().compareTo(LocalDate.now().format(DATE)) < 0;
        auth.setStatus(expired ? PartnerAuthStatusEnum.EXPIRED.getCode() : PartnerAuthStatusEnum.ACTIVE.getCode());
        auth.setSuspendReason(null);
        stampBizUpdate(auth);
        if (authorizationRepository.update(auth) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return expired ? "已解除暂停，但授权已过期，请走续期流程"
                : "授权 " + auth.getAuthNo() + " 已恢复生效";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String terminate(PartnerAuthReasonCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("授权 id 不能为空");
        }
        FePartnerAuthorization auth = authorizationRepository.selectById(cmd.getId());
        if (auth == null || PartnerAuthStatusEnum.TERMINATED.getCode().equals(auth.getStatus())) {
            throw new ServiceException("该授权已终止或不存在");
        }
        assertParentScope(auth.getPartnerId());
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写终止原因，退出必须留痕");
        }
        auth.setStatus(PartnerAuthStatusEnum.TERMINATED.getCode());
        auth.setTerminateReason(cmd.getReason().trim());
        stampBizUpdate(auth);
        if (authorizationRepository.update(auth) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "授权 " + auth.getAuthNo() + " 已终止，历史订单保留留痕";
    }

    // ==================== 渠道订单 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String placeOrder(PartnerChannelOrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("渠道下单信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请先选择下单伙伴");
        }
        if (StringUtils.isBlank(cmd.getRegion()) || StringUtils.isBlank(cmd.getLine())) {
            throw new ServiceException("请选择下单区域与产品线");
        }
        if (cmd.getAmount() == null || cmd.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("订单金额必须大于 0");
        }
        FePartner parent = partnerRepository.selectById(cmd.getPartnerId());
        PartnerScopeGuard.assertScope(parent);

        String region = cmd.getRegion().trim();
        String line = cmd.getLine().trim();
        String today = LocalDate.now().format(DATE);
        List<AuthorizationCalc.AuthView> views = authorizationRepository.selectByPartnerId(cmd.getPartnerId())
                .stream()
                .map(a -> new AuthorizationCalc.AuthView(a,
                        PartnerJsonText.readStringList(a.getRegions()),
                        PartnerJsonText.readStringList(a.getLines())))
                .toList();
        Function<AuthorizationCalc.AuthView, BigDecimal> occupancyOf = view ->
                AuthorizationCalc.sumOpenAmount(channelOrderRepository.selectByAuthIdAndSettleStatus(
                        view.getAuth().getId(), PartnerSettleStatusEnum.OPEN.getCode()));
        AuthorizationCalc.OrderCheckResult check = AuthorizationCalc.checkOrder(
                views, region, line, cmd.getAmount(), "new", null, today, occupancyOf);
        if (!check.getIssues().isEmpty()) {
            throw new ServiceException("下单被拦截：" + String.join("；", check.getIssues()));
        }

        FePartnerChannelOrder order = new FePartnerChannelOrder();
        order.setOrderNo(nextOrderNo("CO"));
        order.setPartnerId(cmd.getPartnerId());
        order.setAuthId(check.getAuthId());
        order.setRegion(region);
        order.setLine(line);
        order.setAmount(cmd.getAmount());
        order.setOrderDate(today);
        order.setSettleStatus(PartnerSettleStatusEnum.OPEN.getCode());
        order.setDelFlag(FLAG_OFF);
        order.setVersion(1);
        stampCreate(order);
        channelOrderRepository.insert(order);
        return "渠道订单已创建，额度已占用";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String settleOrder(PartnerChannelOrderSettleCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("渠道订单 id 不能为空");
        }
        FePartnerChannelOrder order = channelOrderRepository.selectById(cmd.getId());
        if (order == null || PartnerSettleStatusEnum.SETTLED.getCode().equals(order.getSettleStatus())) {
            throw new ServiceException("只有未结清的订单可以结清");
        }
        assertParentScope(order.getPartnerId());
        order.setSettleStatus(PartnerSettleStatusEnum.SETTLED.getCode());
        stampUpdate(order);
        if (channelOrderRepository.update(order) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + order.getOrderNo() + " 已结清，对应额度已释放";
    }

    // ==================== 健康结论 ====================

    @Override
    public List<PartnerAuthHealthDTO> health(String scope) {
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(scope, partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return List.of();
        }
        String today = LocalDate.now().format(DATE);
        List<PartnerAuthHealthDTO> rows = new ArrayList<>();
        for (FePartnerAuthorization auth : authorizationRepository.selectByPartnerIds(scopePartnerIds)) {
            List<String> issues = AuthorizationCalc.authIssuesOf(auth,
                    PartnerJsonText.readStringList(auth.getRegions()),
                    PartnerJsonText.readStringList(auth.getLines()), today);
            if (!issues.isEmpty()) {
                rows.add(new PartnerAuthHealthDTO(auth.getAuthNo(), issues));
            }
        }
        return rows;
    }

    // ==================== 内部工具 ====================

    private FePartnerAuthorization requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("授权 id 不能为空");
        }
        FePartnerAuthorization exist = authorizationRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 状态动作目标：id 必带 + 存在 + 父伙伴范围守卫 */
    private FePartnerAuthorization requireActionTarget(PartnerAuthReasonCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("授权 id 不能为空");
        }
        FePartnerAuthorization auth = requireExists(cmd.getId());
        assertParentScope(auth.getPartnerId());
        return auth;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /** 行内填充伙伴简称（demo partnerName：主档 shortName，缺省回退伙伴 id） */
    private void fillPartnerNames(List<FePartnerAuthorization> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Long> partnerIds = rows.stream().map(FePartnerAuthorization::getPartnerId).distinct().toList();
        Map<Long, FePartner> partners = partnerRepository.selectByIds(partnerIds).stream()
                .collect(Collectors.toMap(FePartner::getId, Function.identity(), (a, b) -> a));
        for (FePartnerAuthorization row : rows) {
            FePartner partner = partners.get(row.getPartnerId());
            row.setPartnerName(partner != null && StringUtils.isNotBlank(partner.getShortName())
                    ? partner.getShortName() : String.valueOf(row.getPartnerId()));
        }
    }

    private List<String> normalizeItems(List<String> items) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (items != null) {
            for (String item : items) {
                if (StringUtils.isNotBlank(item)) {
                    out.add(item.trim());
                }
            }
        }
        return new ArrayList<>(out);
    }

    private void validatePeriod(String validFrom, String validTo) {
        if (StringUtils.isBlank(validFrom) || StringUtils.isBlank(validTo)
                || validTo.compareTo(validFrom) <= 0) {
            throw new ServiceException("失效日必须晚于生效日");
        }
    }

    private void validateCreditLimit(BigDecimal creditLimit) {
        if (creditLimit == null || creditLimit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("授信额度必须大于 0");
        }
    }

    private void validateGrade(String grade) {
        if (!PartnerAuthGradeEnum.isValid(grade)) {
            throw new ServiceException("授权等级非法");
        }
    }

    /** 与生效授权的区域/产品线重叠查重（excludeId 排除自身，修改用） */
    private void assertNoOverlap(Long partnerId, List<String> regions, List<String> lines, Long excludeId) {
        for (FePartnerAuthorization other : authorizationRepository.selectByPartnerId(partnerId)) {
            if (excludeId != null && excludeId.equals(other.getId())) {
                continue;
            }
            if (!PartnerAuthStatusEnum.ACTIVE.getCode().equals(other.getStatus())) {
                continue;
            }
            List<String> otherRegions = PartnerJsonText.readStringList(other.getRegions());
            List<String> otherLines = PartnerJsonText.readStringList(other.getLines());
            boolean regionOverlap = otherRegions.stream().anyMatch(regions::contains);
            boolean lineOverlap = otherLines.stream().anyMatch(lines::contains);
            if (regionOverlap && lineOverlap) {
                throw new ServiceException("与生效授权 " + other.getAuthNo() + " 的区域/产品线重叠，不允许重复授权");
            }
        }
    }

    /** authNo=AUTH-{当前年}-{未删除总数+1 pad4}（编号不设唯一约束，流水仅展示用） */
    private String nextAuthNo() {
        long seq = authorizationRepository.countAll() + 1;
        return "AUTH-" + LocalDate.now().getYear() + "-" + String.format("%04d", seq);
    }

    /** orderNo={前缀}{yyyyMMdd}{(未删除总数+1)%1000 三位} */
    private String nextOrderNo(String prefix) {
        long seq = (channelOrderRepository.countAll() + 1) % 1000;
        return prefix + LocalDate.now().format(DAY_COMPACT) + String.format("%03d", seq);
    }

    /**
     * 授信额度进 credit 台账（契约 §3.2 create 副作用）：按 partner_id upsert，
     * limit=该伙伴全部 active 授权 creditLimit 之和（含本次新行）；
     * 存量行保留 used/terms/status，新行 used=0/terms=月结30/status=normal，归属继承父伙伴。
     * 台账更新遇乐观锁冲突时整体回滚（台账 limit 是功能性数据，不同于跟进时间的展示冗余）。
     */
    private void upsertCreditLedger(FePartner parent) {
        BigDecimal total = BigDecimal.ZERO;
        for (FePartnerAuthorization auth : authorizationRepository.selectByPartnerId(parent.getId())) {
            if (PartnerAuthStatusEnum.ACTIVE.getCode().equals(auth.getStatus()) && auth.getCreditLimit() != null) {
                total = total.add(auth.getCreditLimit());
            }
        }
        FePartnerCredit credit = creditRepository.selectByPartnerId(parent.getId());
        if (credit == null) {
            credit = new FePartnerCredit();
            credit.setPartnerId(parent.getId());
            credit.setDealer(StringUtils.isNotBlank(parent.getShortName())
                    ? parent.getShortName() : parent.getName());
            credit.setLimit(total);
            credit.setUsed(BigDecimal.ZERO);
            credit.setTerms(DEFAULT_TERMS);
            credit.setStatus(PartnerCreditStatusEnum.NORMAL.getCode());
            credit.setOwnerId(parent.getOwnerId());
            credit.setOwnerName(parent.getOwnerName());
            credit.setDeptId(parent.getDeptId());
            credit.setDeptName(parent.getDeptName());
            credit.setDelFlag(FLAG_OFF);
            credit.setVersion(1);
            stampCreate(credit);
            creditRepository.insert(credit);
            return;
        }
        credit.setLimit(total);
        stampUpdate(credit);
        if (creditRepository.update(credit) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /** 展示名：昵称优先，无登录态兜底登录账号（审计列口径） */
    private String displayName() {
        String nick = PartnerAudit.nickName();
        return StringUtils.isNotBlank(nick) ? nick : PartnerAudit.username();
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private void stampCreate(FePartnerAuthorization e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerAuthorization e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    /** 状态动作：业务 updatedBy/updatedAt + 审计列一并维护 */
    private void stampBizUpdate(FePartnerAuthorization e) {
        e.setUpdatedBy(displayName());
        e.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(e);
    }

    // 以下重载供续期单/渠道订单/台账复用审计口径（实体类型不同，审计列同名）
    private void stampCreate(FePartnerAuthRenewal e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerAuthRenewal e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerChannelOrder e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerChannelOrder e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerCredit e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerCredit e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
