package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerAccrualRunCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSettleCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSimulateCmd;
import org.flowengine.partner.application.dto.PartnerAccrualPreviewVO;
import org.flowengine.partner.application.dto.PartnerIncentiveCostVO;
import org.flowengine.partner.application.service.FePartnerIncentiveService;
import org.flowengine.partner.application.support.IncentiveCalc;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.enums.PartnerPayoutTypeEnum;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentivePolicyRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentiveTxnRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统一激励专项动作服务实现（契约 04 卷 §4.2，逐行复刻 demo incentive.ts）。
 * 20261116-chenweihua：只注入 Repository 端口；计算口径统一在 {@link IncentiveCalc}。
 *
 * <ul>
 *   <li>simulate：试算绝不落库；partnerIds 可选后置过滤；total=Σ scale4。</li>
 *   <li>run：政策必须 active；同政策已有计提 → 警告子句 + 覆盖（软删旧记录再插新，
 *       过滤只按 policyId——政策期间唯一，等价同政策同期间，demo 同源）；
 *       payoutType：mdf→cash 其余→deduct；calcTime=今天。</li>
 *   <li>confirm：无前置状态守卫（demo 同源）。</li>
 *   <li>settle：须 confirmed（否则「计提尚未确认，不能兑现」，实现定义文案）；
 *       paid/deducted 重复兑现 → 「该计提已兑现」（契约幂等）。</li>
 *   <li>cost：total=Σ 计提 + Σ 价格保护差价（approved/settled）scale4；
 *       byType 五键恒在，计提按政策类型归集（政策缺失/已软删跳过 byType 但仍计 total，demo 同源）。</li>
 * </ul>
 */
@Slf4j
@Service("partnerIncentiveService")
@RequiredArgsConstructor
public class FePartnerIncentiveServiceImpl implements FePartnerIncentiveService {

    private final FePartnerIncentivePolicyRepository incentivePolicyRepository;
    private final FePartnerIncentiveTxnRepository incentiveTxnRepository;
    private final FePartnerIncentiveAccrualRepository incentiveAccrualRepository;
    private final FePartnerPriceProtectionRepository priceProtectionRepository;
    private final FePartnerTierRepository tierRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String POLICY_NOT_FOUND = "激励政策不存在或已删除";
    private static final String ACCRUAL_NOT_FOUND = "激励计提不存在或已删除";
    private static final String SCOPE_LABEL = "激励计提";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PartnerAccrualPreviewVO simulate(PartnerAccrualSimulateCmd cmd) {
        if (cmd == null || cmd.getPolicyId() == null) {
            throw new ServiceException("请选择激励政策");
        }
        FePartnerIncentivePolicy policy = requirePolicy(cmd.getPolicyId());
        List<IncentiveCalc.Line> lines = computeLines(policy);
        // partnerIds 可选后置过滤
        if (cmd.getPartnerIds() != null && !cmd.getPartnerIds().isEmpty()) {
            Set<Long> wanted = new LinkedHashSet<>(cmd.getPartnerIds());
            lines = lines.stream().filter(l -> wanted.contains(l.partnerId())).toList();
        }
        PartnerAccrualPreviewVO vo = new PartnerAccrualPreviewVO();
        List<PartnerAccrualPreviewVO.Line> voLines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (IncentiveCalc.Line line : lines) {
            PartnerAccrualPreviewVO.Line voLine = new PartnerAccrualPreviewVO.Line();
            voLine.setPartnerId(line.partnerId());
            voLine.setAmount(line.accrualAmount());
            voLine.setBasis(line.baseAmount());
            voLine.setDetail(line.hitNote());
            voLines.add(voLine);
            total = total.add(line.accrualAmount());
        }
        vo.setLines(voLines);
        vo.setTotal(total.setScale(4, RoundingMode.HALF_UP));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String run(PartnerAccrualRunCmd cmd) {
        if (cmd == null || cmd.getPolicyId() == null) {
            throw new ServiceException("请选择激励政策");
        }
        FePartnerIncentivePolicy policy = requirePolicy(cmd.getPolicyId());
        if (!"active".equals(policy.getStatus())) {
            throw new ServiceException("政策不在生效期内，无法计提");
        }
        List<IncentiveCalc.Line> lines = computeLines(policy);
        List<FePartnerIncentiveAccrual> existing = incentiveAccrualRepository.selectByPolicyId(policy.getId());
        String warning = existing.isEmpty() ? ""
                : "「" + policy.getName() + "」本期已计提 " + existing.size() + " 条，重新计提将覆盖；";
        // 覆盖：软删该政策全部旧计提，再插新（demo 同源）
        incentiveAccrualRepository.deleteByPolicyId(policy.getId());
        String calcTime = LocalDate.now().format(DATE);
        String payoutType = "mdf".equals(policy.getType()) ? "cash" : "deduct";
        for (IncentiveCalc.Line line : lines) {
            FePartnerIncentiveAccrual entity = new FePartnerIncentiveAccrual();
            entity.setPolicyId(policy.getId());
            entity.setPartnerId(line.partnerId());
            entity.setPeriod(policy.getPeriod());
            entity.setBaseAmount(line.baseAmount());
            entity.setAccrualAmount(line.accrualAmount());
            entity.setPayoutStatus("accrued");
            entity.setPayoutType(payoutType);
            entity.setCalcTime(calcTime);
            entity.setHitNote(line.hitNote());
            entity.setVersion(1);
            entity.setOwnerId(PartnerAudit.userId());
            entity.setOwnerName(PartnerAudit.nickName());
            entity.setDeptId(PartnerAudit.deptId());
            entity.setDeptName(PartnerAudit.deptName());
            entity.setDelFlag(FLAG_OFF);
            entity.setCreateBy(PartnerAudit.username());
            entity.setCreateTime(LocalDateTime.now());
            entity.setUpdateBy(PartnerAudit.username());
            entity.setUpdateTime(LocalDateTime.now());
            incentiveAccrualRepository.insert(entity);
        }
        return warning + "「" + policy.getName() + "」计提完成，共 " + lines.size() + " 条";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id) {
        FePartnerIncentiveAccrual entity = requireAccrual(id);
        entity.setPayoutStatus("confirmed");
        stampUpdate(entity);
        if (incentiveAccrualRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settle(Long id, PartnerAccrualSettleCmd cmd) {
        FePartnerIncentiveAccrual entity = requireAccrual(id);
        if (cmd == null) {
            throw new ServiceException("兑现信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getPayoutType())) {
            throw new ServiceException("兑付方式为必填项");
        }
        String payoutType = cmd.getPayoutType().trim();
        if (!PartnerPayoutTypeEnum.isValid(payoutType)) {
            throw new ServiceException("兑付方式不正确，应为 deduct/cash");
        }
        // 契约 §4.2 幂等：同一计提重复兑现不得重复生成抵扣/付款单
        if ("paid".equals(entity.getPayoutStatus()) || "deducted".equals(entity.getPayoutStatus())) {
            throw new ServiceException("该计提已兑现");
        }
        // 契约 §4.2：只有已确认的计提才能兑现
        if (!"confirmed".equals(entity.getPayoutStatus())) {
            throw new ServiceException("计提尚未确认，不能兑现");
        }
        entity.setPayoutType(payoutType);
        entity.setPayoutStatus("deduct".equals(payoutType) ? "deducted" : "paid");
        stampUpdate(entity);
        if (incentiveAccrualRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    public PartnerIncentiveCostVO cost(Long partnerId) {
        List<FePartnerIncentiveAccrual> accruals = partnerId == null
                ? incentiveAccrualRepository.selectAll()
                : incentiveAccrualRepository.selectByPartnerId(partnerId);
        BigDecimal accrualSum = BigDecimal.ZERO;
        for (FePartnerIncentiveAccrual a : accruals) {
            accrualSum = accrualSum.add(nz(a.getAccrualAmount()));
        }
        BigDecimal protectionSum = BigDecimal.ZERO;
        for (FePartnerPriceProtection p : priceProtectionRepository.selectAll()) {
            if (partnerId != null && !partnerId.equals(p.getPartnerId())) {
                continue;
            }
            if ("approved".equals(p.getStatus()) || "settled".equals(p.getStatus())) {
                protectionSum = protectionSum.add(nz(p.getDiffAmount()));
            }
        }

        // byType 五键恒在；计提按政策类型归集（政策缺失/已软删 → 跳过 byType 但仍计 total）
        Map<String, BigDecimal> byType = new LinkedHashMap<>();
        byType.put("rebate", BigDecimal.ZERO);
        byType.put("mdf", BigDecimal.ZERO);
        byType.put("spif", BigDecimal.ZERO);
        byType.put("ship_debit", BigDecimal.ZERO);
        byType.put("price_protection", BigDecimal.ZERO);
        Set<Long> policyIds = new LinkedHashSet<>();
        for (FePartnerIncentiveAccrual a : accruals) {
            if (a.getPolicyId() != null) {
                policyIds.add(a.getPolicyId());
            }
        }
        Map<Long, String> policyTypeById = new LinkedHashMap<>();
        if (!policyIds.isEmpty()) {
            for (FePartnerIncentivePolicy p : incentivePolicyRepository.selectByIds(policyIds)) {
                policyTypeById.put(p.getId(), p.getType());
            }
        }
        for (FePartnerIncentiveAccrual a : accruals) {
            String type = policyTypeById.get(a.getPolicyId());
            if (type != null && byType.containsKey(type)) {
                byType.put(type, byType.get(type).add(nz(a.getAccrualAmount())).setScale(4, RoundingMode.HALF_UP));
            }
        }
        byType.put("price_protection",
                byType.get("price_protection").add(protectionSum).setScale(4, RoundingMode.HALF_UP));

        PartnerIncentiveCostVO vo = new PartnerIncentiveCostVO();
        vo.setTotal(accrualSum.add(protectionSum).setScale(4, RoundingMode.HALF_UP));
        vo.setByType(byType);
        return vo;
    }

    // ==================== 私有辅助 ====================

    /** 引擎取数：公司全量交易（按政策期间 + 基准类型过滤在引擎内）+ 治理域全量分层 */
    private List<IncentiveCalc.Line> computeLines(FePartnerIncentivePolicy policy) {
        List<FePartnerIncentiveTxn> txns = incentiveTxnRepository
                .selectByPeriodAndType(policy.getPeriod(), policy.getBaseType());
        List<FePartnerTier> tiers = tierRepository.selectByPartnerIds(null);
        return IncentiveCalc.simulate(policy, txns, tiers);
    }

    private FePartnerIncentivePolicy requirePolicy(Long id) {
        FePartnerIncentivePolicy policy = incentivePolicyRepository.selectById(id);
        if (policy == null) {
            throw new ServiceException(POLICY_NOT_FOUND);
        }
        return policy;
    }

    private FePartnerIncentiveAccrual requireAccrual(Long id) {
        if (id == null) {
            throw new ServiceException("激励计提 id 不能为空");
        }
        FePartnerIncentiveAccrual entity = incentiveAccrualRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(ACCRUAL_NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void stampUpdate(FePartnerIncentiveAccrual e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}