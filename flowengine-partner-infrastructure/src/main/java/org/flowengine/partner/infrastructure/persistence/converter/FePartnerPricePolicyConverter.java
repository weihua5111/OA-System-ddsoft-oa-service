package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.infrastructure.persistence.FePartnerPricePolicyPO;

/**
 * FePartnerPricePolicy 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列、无归属列，两侧同形直传。
 */
public final class FePartnerPricePolicyConverter {

    private FePartnerPricePolicyConverter() {
    }

    public static FePartnerPricePolicy toDomain(FePartnerPricePolicyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPricePolicy entity = new FePartnerPricePolicy();
        entity.setId(po.getId());
        entity.setProduct(po.getProduct());
        entity.setFactory(po.getFactory());
        entity.setWholesale(po.getWholesale());
        entity.setDistribution(po.getDistribution());
        entity.setRetail(po.getRetail());
        entity.setMinPrice(po.getMinPrice());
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

    public static FePartnerPricePolicyPO toPO(FePartnerPricePolicy entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPricePolicyPO po = new FePartnerPricePolicyPO();
        po.setId(entity.getId());
        po.setProduct(entity.getProduct());
        po.setFactory(entity.getFactory());
        po.setWholesale(entity.getWholesale());
        po.setDistribution(entity.getDistribution());
        po.setRetail(entity.getRetail());
        po.setMinPrice(entity.getMinPrice());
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