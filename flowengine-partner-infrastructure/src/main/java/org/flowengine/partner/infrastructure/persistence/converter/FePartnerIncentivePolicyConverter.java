package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentivePolicyPO;

/**
 * FePartnerIncentivePolicy 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：实体 desc ↔ PO policyDesc（policy_desc 列，避 SQL 关键字）。
 */
public final class FePartnerIncentivePolicyConverter {

    private FePartnerIncentivePolicyConverter() {
    }

    public static FePartnerIncentivePolicy toDomain(FePartnerIncentivePolicyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerIncentivePolicy entity = new FePartnerIncentivePolicy();
        entity.setId(po.getId());
        entity.setType(po.getType());
        entity.setName(po.getName());
        entity.setPartnerScope(po.getPartnerScope());
        entity.setBaseType(po.getBaseType());
        entity.setCalcType(po.getCalcType());
        entity.setThreshold(po.getThreshold());
        entity.setRate(po.getRate());
        entity.setTierBonusRate(po.getTierBonusRate());
        entity.setBonusTierScope(po.getBonusTierScope());
        entity.setPeriod(po.getPeriod());
        entity.setStatus(po.getStatus());
        entity.setBudget(po.getBudget());
        entity.setDesc(po.getPolicyDesc());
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

    public static FePartnerIncentivePolicyPO toPO(FePartnerIncentivePolicy entity) {
        if (entity == null) {
            return null;
        }
        FePartnerIncentivePolicyPO po = new FePartnerIncentivePolicyPO();
        po.setId(entity.getId());
        po.setType(entity.getType());
        po.setName(entity.getName());
        po.setPartnerScope(entity.getPartnerScope());
        po.setBaseType(entity.getBaseType());
        po.setCalcType(entity.getCalcType());
        po.setThreshold(entity.getThreshold());
        po.setRate(entity.getRate());
        po.setTierBonusRate(entity.getTierBonusRate());
        po.setBonusTierScope(entity.getBonusTierScope());
        po.setPeriod(entity.getPeriod());
        po.setStatus(entity.getStatus());
        po.setBudget(entity.getBudget());
        po.setPolicyDesc(entity.getDesc());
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
