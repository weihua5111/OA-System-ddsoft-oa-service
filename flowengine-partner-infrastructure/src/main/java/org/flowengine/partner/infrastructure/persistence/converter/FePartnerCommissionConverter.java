package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.infrastructure.persistence.FePartnerCommissionPO;

/**
 * FePartnerCommission 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：partner/deal/amount/rate/status 同名直映（A.45，rate 0–1）。
 */
public final class FePartnerCommissionConverter {

    private FePartnerCommissionConverter() {
    }

    public static FePartnerCommission toDomain(FePartnerCommissionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerCommission entity = new FePartnerCommission();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setDeal(po.getDeal());
        entity.setAmount(po.getAmount());
        entity.setRate(po.getRate());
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

    public static FePartnerCommissionPO toPO(FePartnerCommission entity) {
        if (entity == null) {
            return null;
        }
        FePartnerCommissionPO po = new FePartnerCommissionPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setDeal(entity.getDeal());
        po.setAmount(entity.getAmount());
        po.setRate(entity.getRate());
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