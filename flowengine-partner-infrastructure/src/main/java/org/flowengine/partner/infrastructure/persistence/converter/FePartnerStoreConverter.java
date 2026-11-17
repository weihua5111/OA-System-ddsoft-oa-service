package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.infrastructure.persistence.FePartnerStorePO;

/**
 * FePartnerStore 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列，两侧同形直传。
 */
public final class FePartnerStoreConverter {

    private FePartnerStoreConverter() {
    }

    public static FePartnerStore toDomain(FePartnerStorePO po) {
        if (po == null) {
            return null;
        }
        FePartnerStore entity = new FePartnerStore();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setName(po.getName());
        entity.setCity(po.getCity());
        entity.setArea(po.getArea());
        entity.setStatus(po.getStatus());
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

    public static FePartnerStorePO toPO(FePartnerStore entity) {
        if (entity == null) {
            return null;
        }
        FePartnerStorePO po = new FePartnerStorePO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setName(entity.getName());
        po.setCity(entity.getCity());
        po.setArea(entity.getArea());
        po.setStatus(entity.getStatus());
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