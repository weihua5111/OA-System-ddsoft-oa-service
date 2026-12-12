package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrHandoverItem;
import org.flowengine.infrastructure.hr.persistence.HrHandoverItemPO;

/**
 * HrHandoverItem 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrHandoverItemConverter {

    private HrHandoverItemConverter() {
    }

    public static HrHandoverItem toDomain(HrHandoverItemPO po) {
        if (po == null) {
            return null;
        }
        HrHandoverItem entity = new HrHandoverItem();
        entity.setId(po.getId());
        entity.setOffboardingId(po.getOffboardingId());
        entity.setItem(po.getItem());
        entity.setOwner(po.getOwner());
        entity.setDone(po.getDone());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static HrHandoverItemPO toPO(HrHandoverItem entity) {
        if (entity == null) {
            return null;
        }
        HrHandoverItemPO po = new HrHandoverItemPO();
        po.setId(entity.getId());
        po.setOffboardingId(entity.getOffboardingId());
        po.setItem(entity.getItem());
        po.setOwner(entity.getOwner());
        po.setDone(entity.getDone());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
