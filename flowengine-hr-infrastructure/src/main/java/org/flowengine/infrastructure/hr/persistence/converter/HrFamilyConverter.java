package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrFamily;
import org.flowengine.infrastructure.hr.persistence.HrFamilyPO;

/**
 * HrFamily 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrFamilyConverter {

    private HrFamilyConverter() {
    }

    public static HrFamily toDomain(HrFamilyPO po) {
        if (po == null) {
            return null;
        }
        HrFamily entity = new HrFamily();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setName(po.getName());
        entity.setRelation(po.getRelation());
        entity.setPhone(po.getPhone());
        entity.setWorkUnit(po.getWorkUnit());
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

    public static HrFamilyPO toPO(HrFamily entity) {
        if (entity == null) {
            return null;
        }
        HrFamilyPO po = new HrFamilyPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setName(entity.getName());
        po.setRelation(entity.getRelation());
        po.setPhone(entity.getPhone());
        po.setWorkUnit(entity.getWorkUnit());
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
