package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.infrastructure.persistence.FePartnerSalesTargetPO;

/**
 * FePartnerSalesTarget 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列，两侧同形直传。
 */
public final class FePartnerSalesTargetConverter {

    private FePartnerSalesTargetConverter() {
    }

    public static FePartnerSalesTarget toDomain(FePartnerSalesTargetPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSalesTarget entity = new FePartnerSalesTarget();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setDealer(po.getDealer());
        entity.setPeriod(po.getPeriod());
        entity.setTarget(po.getTarget());
        entity.setAchieved(po.getAchieved());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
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

    public static FePartnerSalesTargetPO toPO(FePartnerSalesTarget entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSalesTargetPO po = new FePartnerSalesTargetPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setDealer(entity.getDealer());
        po.setPeriod(entity.getPeriod());
        po.setTarget(entity.getTarget());
        po.setAchieved(entity.getAchieved());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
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