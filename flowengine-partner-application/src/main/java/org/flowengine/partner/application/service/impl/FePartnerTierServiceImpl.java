package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerTierCmd;
import org.flowengine.partner.application.cmd.PartnerTierUpdateCmd;
import org.flowengine.partner.application.service.FePartnerTierService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.application.support.PartnerTierPolicy;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.enums.PartnerTierQuadrantEnum;
import org.flowengine.partner.domain.query.FePartnerTierQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴 Kraljic 分层应用服务（契约 01 卷资源 partnerTier，owner 档子资源）。
 * 20261116-chenweihua：只注入 Repository 端口（分层端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：分层表无 owner_id/dept_id 列，列表经 {@link PartnerSubResourceScope}
 * 收敛，单条操作加载父伙伴后走 {@link PartnerScopeGuard#assertScope}。
 *
 * <p><b>quadrant 触发政策重算</b>：通用 PUT 与 update 动作共用 {@link #applyTierPatch} ——
 * quadrant 非空时按 {@link PartnerTierPolicy#policyOf} 重算 7 政策字段（非法回退 T3）；
 * 区别只在 update 动作要求 reason 必填落 remark（契约比 demo 严，从契约）。
 * updatedAt 映射 update_time 列，由审计 updateTime 承载，不另设列。
 */
@Slf4j
@Service("partnerTierService")
@RequiredArgsConstructor
public class FePartnerTierServiceImpl implements FePartnerTierService {

    private final FePartnerTierRepository tierRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "分层记录不存在或已删除";

    @Override
    public PageResult<FePartnerTier> page(int pageNum, int pageSize, FePartnerTierQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerTierQuery effective = query == null ? new FePartnerTierQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return tierRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerTier detail(Long id) {
        FePartnerTier exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerTierCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("分层信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getRoleType())) {
            throw new ServiceException("角色维度不能为空");
        }
        if (!PartnerRoleTypeEnum.isValid(cmd.getRoleType())) {
            throw new ServiceException("角色取值非法：" + cmd.getRoleType());
        }
        assertParentScope(cmd.getPartnerId());
        // 每伙伴每角色至多一条分层（部分唯一索引 uk_partner_tier_role 兜底，冲突先翻译成中文文案）
        boolean duplicated = tierRepository.selectByPartnerId(cmd.getPartnerId()).stream()
                .anyMatch(t -> t != null && cmd.getRoleType().equals(t.getRoleType()));
        if (duplicated) {
            throw new ServiceException("该伙伴此角色已有分层记录，请直接调整");
        }

        FePartnerTier entity = new FePartnerTier();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setRoleType(cmd.getRoleType());
        entity.setSpendAmount(cmd.getSpendAmount() == null ? BigDecimal.ZERO : cmd.getSpendAmount());
        entity.setRiskLevel(normalizeRiskLevel(cmd.getRiskLevel(), 0));
        entity.setOwner(cmd.getOwner());
        // 象限缺省按采购额/风险分判定（demo quadrantOf），再按象限落政策字段
        String quadrant = StringUtils.isBlank(cmd.getQuadrant())
                ? PartnerTierPolicy.quadrantOf(entity.getSpendAmount(), entity.getRiskLevel())
                : cmd.getQuadrant();
        if (!PartnerTierQuadrantEnum.isValid(quadrant)) {
            throw new ServiceException("分层取值非法");
        }
        entity.setQuadrant(quadrant);
        applyPolicy(entity, PartnerTierPolicy.policyOf(quadrant));
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return tierRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerTierCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("分层记录 id 不能为空");
        }
        FePartnerTier exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        applyTierPatch(exist, cmd);
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (tierRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的分层记录");
        }
        for (Long id : ids) {
            FePartnerTier exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        tierRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String adjust(PartnerTierUpdateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("分层记录 id 不能为空");
        }
        FePartnerTier exist = requireExists(cmd.getId());
        assertParentScope(exist.getPartnerId());
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写分层调整原因");
        }
        if (cmd.getPatch() == null) {
            throw new ServiceException("分层调整内容不能为空");
        }
        applyTierPatch(exist, cmd.getPatch());
        // reason 落 remark 留痕（PartnerTier DTO 无 reason/remark 字段，仅内部列）
        exist.setRemark(cmd.getReason().trim());
        exist.setUpdateBy(PartnerAudit.username());
        // updatedAt 置当日：Converter 从 updateTime 映射 updatedAt（迁移 10 口径，不另设列）
        exist.setUpdateTime(LocalDateTime.now());
        if (tierRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "「" + exist.getTierName() + "」分层已更新";
    }

    // ==================== 内部工具 ====================

    private FePartnerTier requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("分层记录 id 不能为空");
        }
        FePartnerTier exist = tierRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /**
     * 应用部分更新（通用 PUT 与 update 动作共用，demo updateTier 的 Object.assign + 政策重算逐字）：
     * 非 null 字段才应用；partnerId/id/version 不在此处碰；
     * quadrant 非空 → 校验 + 重算 7 政策字段（显式传入的政策字段被重算覆盖）。
     */
    private void applyTierPatch(FePartnerTier entity, PartnerTierCmd patch) {
        if (patch == null) {
            return;
        }
        if (StringUtils.isNotBlank(patch.getRoleType())) {
            if (!PartnerRoleTypeEnum.isValid(patch.getRoleType())) {
                throw new ServiceException("角色取值非法：" + patch.getRoleType());
            }
            entity.setRoleType(patch.getRoleType());
        }
        if (patch.getSpendAmount() != null) {
            entity.setSpendAmount(patch.getSpendAmount());
        }
        if (patch.getRiskLevel() != null) {
            entity.setRiskLevel(normalizeRiskLevel(patch.getRiskLevel(), entity.getRiskLevel()));
        }
        if (patch.getOwner() != null) {
            entity.setOwner(patch.getOwner());
        }
        if (patch.getTierCode() != null) {
            entity.setTierCode(patch.getTierCode());
        }
        if (patch.getTierName() != null) {
            entity.setTierName(patch.getTierName());
        }
        if (patch.getGovernanceLevel() != null) {
            entity.setGovernanceLevel(patch.getGovernanceLevel());
        }
        if (patch.getReviewCycle() != null) {
            entity.setReviewCycle(patch.getReviewCycle());
        }
        if (patch.getApprovalLevel() != null) {
            entity.setApprovalLevel(patch.getApprovalLevel());
        }
        if (patch.getPaymentTerm() != null) {
            entity.setPaymentTerm(patch.getPaymentTerm());
        }
        if (patch.getQbrEnabled() != null) {
            entity.setQbrEnabled(patch.getQbrEnabled());
        }
        if (StringUtils.isNotBlank(patch.getQuadrant())) {
            if (!PartnerTierQuadrantEnum.isValid(patch.getQuadrant())) {
                throw new ServiceException("分层取值非法");
            }
            entity.setQuadrant(patch.getQuadrant());
            applyPolicy(entity, PartnerTierPolicy.policyOf(patch.getQuadrant()));
        }
    }

    /** 按政策种子落 7 个政策字段（demo updateTier 的 quadrant 分支逐字） */
    private void applyPolicy(FePartnerTier entity, PartnerTierPolicy.Policy policy) {
        entity.setTierCode(policy.getTierCode());
        entity.setTierName(policy.getTierName());
        entity.setGovernanceLevel(policy.getGovernanceLevel());
        entity.setReviewCycle(policy.getReviewCycle());
        entity.setApprovalLevel(policy.getApprovalLevel());
        entity.setPaymentTerm(policy.getPaymentTerm());
        entity.setQbrEnabled(policy.getQbrEnabled());
    }

    private Integer normalizeRiskLevel(Integer riskLevel, Integer fallback) {
        if (riskLevel == null) {
            return fallback == null ? 0 : fallback;
        }
        if (riskLevel < 0 || riskLevel > 100) {
            throw new ServiceException("风险评分必须在 0 ~ 100 之间");
        }
        return riskLevel;
    }
}