package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.infrastructure.persistence.FePartnerTierPO;

import java.time.format.DateTimeFormatter;

/**
 * 20261116-chenweihua
 * FePartnerTier 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 *
 * <p><b>updatedAt 映射 update_time 列</b>（迁移 10 口径，不另设列）：
 * toDomain 输出 yyyy-MM-dd；toPO <b>忽略</b> entity.updatedAt —— 审计 updateTime 由应用服务
 * 显式写入（分层调整置当日），避免两个来源互相覆盖。
 */
public final class FePartnerTierConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerTierConverter() {
    }

    public static FePartnerTier toDomain(FePartnerTierPO po) {
        if (po == null) {
            return null;
        }
        FePartnerTier entity = new FePartnerTier();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setRoleType(po.getRoleType());
        entity.setQuadrant(po.getQuadrant());
        entity.setTierCode(po.getTierCode());
        entity.setTierName(po.getTierName());
        entity.setSpendAmount(po.getSpendAmount());
        entity.setRiskLevel(po.getRiskLevel());
        entity.setGovernanceLevel(po.getGovernanceLevel());
        entity.setReviewCycle(po.getReviewCycle());
        entity.setApprovalLevel(po.getApprovalLevel());
        entity.setPaymentTerm(po.getPaymentTerm());
        entity.setQbrEnabled(po.getQbrEnabled());
        entity.setOwner(po.getOwner());
        entity.setUpdatedAt(po.getUpdateTime() == null ? null : po.getUpdateTime().format(DATE));
        entity.setVersion(po.getVersion());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerTierPO toPO(FePartnerTier entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTierPO po = new FePartnerTierPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setRoleType(entity.getRoleType());
        po.setQuadrant(entity.getQuadrant());
        po.setTierCode(entity.getTierCode());
        po.setTierName(entity.getTierName());
        po.setSpendAmount(entity.getSpendAmount());
        po.setRiskLevel(entity.getRiskLevel());
        po.setGovernanceLevel(entity.getGovernanceLevel());
        po.setReviewCycle(entity.getReviewCycle());
        po.setApprovalLevel(entity.getApprovalLevel());
        po.setPaymentTerm(entity.getPaymentTerm());
        po.setQbrEnabled(entity.getQbrEnabled());
        po.setOwner(entity.getOwner());
        // updatedAt 不回写：审计 updateTime 权威（应用服务显式写入）
        po.setVersion(entity.getVersion());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
