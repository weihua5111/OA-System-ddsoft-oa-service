package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.infrastructure.persistence.FePartnerRebatePolicyPO;

/**
 * FePartnerRebatePolicy 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：全文本/枚举列，无日期转换。
 */
public final class FePartnerRebatePolicyConverter {

    private FePartnerRebatePolicyConverter() {
    }

    public static FePartnerRebatePolicy toDomain(FePartnerRebatePolicyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRebatePolicy entity = new FePartnerRebatePolicy();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setType(po.getType());
        entity.setTiers(po.getTiers());
        entity.setPeriod(po.getPeriod());
        entity.setStatus(po.getStatus());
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

    public static FePartnerRebatePolicyPO toPO(FePartnerRebatePolicy entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRebatePolicyPO po = new FePartnerRebatePolicyPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setType(entity.getType());
        po.setTiers(entity.getTiers());
        po.setPeriod(entity.getPeriod());
        po.setStatus(entity.getStatus());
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
