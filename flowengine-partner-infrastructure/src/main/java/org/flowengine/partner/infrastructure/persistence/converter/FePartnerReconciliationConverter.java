package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.infrastructure.persistence.FePartnerReconciliationPO;

/**
 * FePartnerReconciliation 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerReconciliationConverter {

    private FePartnerReconciliationConverter() {
    }

    public static FePartnerReconciliation toDomain(FePartnerReconciliationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerReconciliation entity = new FePartnerReconciliation();
        entity.setId(po.getId());
        entity.setRecNo(po.getRecNo());
        entity.setSupplier(po.getSupplier());
        entity.setPeriod(po.getPeriod());
        entity.setAmount(po.getAmount());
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

    public static FePartnerReconciliationPO toPO(FePartnerReconciliation entity) {
        if (entity == null) {
            return null;
        }
        FePartnerReconciliationPO po = new FePartnerReconciliationPO();
        po.setId(entity.getId());
        po.setRecNo(entity.getRecNo());
        po.setSupplier(entity.getSupplier());
        po.setPeriod(entity.getPeriod());
        po.setAmount(entity.getAmount());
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