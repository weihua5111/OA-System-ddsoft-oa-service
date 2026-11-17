package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.infrastructure.persistence.FePartnerMdfApplyPO;

/**
 * FePartnerMdfApply 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua。
 */
public final class FePartnerMdfApplyConverter {

    private FePartnerMdfApplyConverter() {
    }

    public static FePartnerMdfApply toDomain(FePartnerMdfApplyPO po) {
        if (po == null) {
            return null;
        }
        FePartnerMdfApply entity = new FePartnerMdfApply();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setActivity(po.getActivity());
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

    public static FePartnerMdfApplyPO toPO(FePartnerMdfApply entity) {
        if (entity == null) {
            return null;
        }
        FePartnerMdfApplyPO po = new FePartnerMdfApplyPO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setActivity(entity.getActivity());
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
