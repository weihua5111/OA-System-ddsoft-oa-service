package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.infrastructure.persistence.FePartnerPosMonthlyPO;

/**
 * FePartnerPosMonthly 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：month 为 yyyy-MM 字符串，两侧同形直传，无日期边界转换。
 */
public final class FePartnerPosMonthlyConverter {

    private FePartnerPosMonthlyConverter() {
    }

    public static FePartnerPosMonthly toDomain(FePartnerPosMonthlyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPosMonthly entity = new FePartnerPosMonthly();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setMonth(po.getMonth());
        entity.setSellIn(po.getSellIn());
        entity.setSellOut(po.getSellOut());
        entity.setReturns(po.getReturns());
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

    public static FePartnerPosMonthlyPO toPO(FePartnerPosMonthly entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPosMonthlyPO po = new FePartnerPosMonthlyPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setMonth(entity.getMonth());
        po.setSellIn(entity.getSellIn());
        po.setSellOut(entity.getSellOut());
        po.setReturns(entity.getReturns());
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