package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.infrastructure.persistence.FePartnerContactPO;

/**
 * 20261115-chenweihua
 * FePartnerContact 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 联系人无业务日期字段，审计时间戳两侧均 LocalDateTime 直传；isPrimary Boolean 直传。
 */
public final class FePartnerContactConverter {

    private FePartnerContactConverter() {
    }

    public static FePartnerContact toDomain(FePartnerContactPO po) {
        if (po == null) {
            return null;
        }
        FePartnerContact entity = new FePartnerContact();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setName(po.getName());
        entity.setTitle(po.getTitle());
        entity.setDecisionRole(po.getDecisionRole());
        entity.setPhone(po.getPhone());
        entity.setEmail(po.getEmail());
        entity.setIsPrimary(po.getIsPrimary());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerContactPO toPO(FePartnerContact entity) {
        if (entity == null) {
            return null;
        }
        FePartnerContactPO po = new FePartnerContactPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setName(entity.getName());
        po.setTitle(entity.getTitle());
        po.setDecisionRole(entity.getDecisionRole());
        po.setPhone(entity.getPhone());
        po.setEmail(entity.getEmail());
        po.setIsPrimary(entity.getIsPrimary());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}