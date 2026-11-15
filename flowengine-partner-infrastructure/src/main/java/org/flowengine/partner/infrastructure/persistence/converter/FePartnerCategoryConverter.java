package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.infrastructure.persistence.FePartnerCategoryPO;

/**
 * 20261115-chenweihua
 * FePartnerCategory 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 分类无业务日期字段（仅审计时间戳，两侧均 LocalDateTime 直传），故无日期解析边界。
 */
public final class FePartnerCategoryConverter {

    private FePartnerCategoryConverter() {
    }

    public static FePartnerCategory toDomain(FePartnerCategoryPO po) {
        if (po == null) {
            return null;
        }
        FePartnerCategory entity = new FePartnerCategory();
        entity.setId(po.getId());
        entity.setParentId(po.getParentId());
        entity.setName(po.getName());
        entity.setCode(po.getCode());
        entity.setType(po.getType());
        entity.setSort(po.getSort());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerCategoryPO toPO(FePartnerCategory entity) {
        if (entity == null) {
            return null;
        }
        FePartnerCategoryPO po = new FePartnerCategoryPO();
        po.setId(entity.getId());
        po.setParentId(entity.getParentId());
        po.setName(entity.getName());
        po.setCode(entity.getCode());
        po.setType(entity.getType());
        po.setSort(entity.getSort());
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