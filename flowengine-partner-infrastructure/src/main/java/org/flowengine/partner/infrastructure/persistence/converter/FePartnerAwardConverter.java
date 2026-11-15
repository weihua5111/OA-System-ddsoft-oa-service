package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.infrastructure.persistence.FePartnerAwardPO;

/**
 * FePartnerAward 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerAwardConverter {

    private FePartnerAwardConverter() {
    }

    public static FePartnerAward toDomain(FePartnerAwardPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAward entity = new FePartnerAward();
        entity.setId(po.getId());
        entity.setRfqId(po.getRfqId());
        entity.setPartnerId(po.getPartnerId());
        entity.setShare(po.getShare());
        entity.setAmount(po.getAmount());
        entity.setReason(po.getReason());
        entity.setAwardedBy(po.getAwardedBy());
        entity.setAwardedAt(po.getAwardedAt());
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

    public static FePartnerAwardPO toPO(FePartnerAward entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAwardPO po = new FePartnerAwardPO();
        po.setId(entity.getId());
        po.setRfqId(entity.getRfqId());
        po.setPartnerId(entity.getPartnerId());
        po.setShare(entity.getShare());
        po.setAmount(entity.getAmount());
        po.setReason(entity.getReason());
        po.setAwardedBy(entity.getAwardedBy());
        po.setAwardedAt(entity.getAwardedAt());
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