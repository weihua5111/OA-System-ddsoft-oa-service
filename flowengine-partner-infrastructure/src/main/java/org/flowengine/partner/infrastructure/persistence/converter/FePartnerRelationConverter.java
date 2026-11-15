package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.infrastructure.persistence.FePartnerRelationPO;

/**
 * 20261115-chenweihua
 * FePartnerRelation 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 契约字段 desc ↔ 落库列 relation_desc 在此映射；无日期列，纯字段搬运。
 */
public final class FePartnerRelationConverter {

    private FePartnerRelationConverter() {
    }

    public static FePartnerRelation toDomain(FePartnerRelationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRelation entity = new FePartnerRelation();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setRelatedPartnerId(po.getRelatedPartnerId());
        entity.setRelatedName(po.getRelatedName());
        entity.setRelationType(po.getRelationType());
        entity.setDesc(po.getRelationDesc());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerRelationPO toPO(FePartnerRelation entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRelationPO po = new FePartnerRelationPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setRelatedPartnerId(entity.getRelatedPartnerId());
        po.setRelatedName(entity.getRelatedName());
        po.setRelationType(entity.getRelationType());
        po.setRelationDesc(entity.getDesc());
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