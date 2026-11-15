package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.infrastructure.persistence.FePartnerTagPO;

/**
 * 20261115-chenweihua
 * FePartnerTag 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 标签无业务日期字段，审计时间戳两侧均 LocalDateTime 直传。
 */
public final class FePartnerTagConverter {

    private FePartnerTagConverter() {
    }

    public static FePartnerTag toDomain(FePartnerTagPO po) {
        if (po == null) {
            return null;
        }
        FePartnerTag entity = new FePartnerTag();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setColor(po.getColor());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerTagPO toPO(FePartnerTag entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTagPO po = new FePartnerTagPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setColor(entity.getColor());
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