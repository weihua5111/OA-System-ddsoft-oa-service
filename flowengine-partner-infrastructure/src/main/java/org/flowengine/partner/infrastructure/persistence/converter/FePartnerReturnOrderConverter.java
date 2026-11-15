package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerReturnOrderPO;

/**
 * FePartnerReturnOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerReturnOrderConverter {

    private FePartnerReturnOrderConverter() {
    }

    public static FePartnerReturnOrder toDomain(FePartnerReturnOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerReturnOrder entity = new FePartnerReturnOrder();
        entity.setId(po.getId());
        entity.setRetNo(po.getRetNo());
        entity.setPoNo(po.getPoNo());
        entity.setSupplier(po.getSupplier());
        entity.setReason(po.getReason());
        entity.setAmount(po.getAmount());
        entity.setType(po.getType());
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

    public static FePartnerReturnOrderPO toPO(FePartnerReturnOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerReturnOrderPO po = new FePartnerReturnOrderPO();
        po.setId(entity.getId());
        po.setRetNo(entity.getRetNo());
        po.setPoNo(entity.getPoNo());
        po.setSupplier(entity.getSupplier());
        po.setReason(entity.getReason());
        po.setAmount(entity.getAmount());
        po.setType(entity.getType());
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