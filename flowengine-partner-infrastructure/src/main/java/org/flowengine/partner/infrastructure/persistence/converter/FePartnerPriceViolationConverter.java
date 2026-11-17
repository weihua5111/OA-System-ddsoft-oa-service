package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceViolationPO;

/**
 * FePartnerPriceViolation 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列，两侧同形直传。
 */
public final class FePartnerPriceViolationConverter {

    private FePartnerPriceViolationConverter() {
    }

    public static FePartnerPriceViolation toDomain(FePartnerPriceViolationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceViolation entity = new FePartnerPriceViolation();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setType(po.getType());
        entity.setBatch(po.getBatch());
        entity.setRegion(po.getRegion());
        entity.setStatus(po.getStatus());
        entity.setPenalty(po.getPenalty());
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

    public static FePartnerPriceViolationPO toPO(FePartnerPriceViolation entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceViolationPO po = new FePartnerPriceViolationPO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setType(entity.getType());
        po.setBatch(entity.getBatch());
        po.setRegion(entity.getRegion());
        po.setStatus(entity.getStatus());
        po.setPenalty(entity.getPenalty());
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