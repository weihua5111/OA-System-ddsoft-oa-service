package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.infrastructure.hr.persistence.HrHeadcountPO;

/**
 * HrHeadcount 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrHeadcountConverter {

    private HrHeadcountConverter() {
    }

    public static HrHeadcount toDomain(HrHeadcountPO po) {
        if (po == null) {
            return null;
        }
        HrHeadcount entity = new HrHeadcount();
        entity.setId(po.getId());
        entity.setDeptId(po.getDeptId());
        entity.setPostId(po.getPostId());
        entity.setYear(po.getYear());
        entity.setCount(po.getCount());
        entity.setReason(po.getReason());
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

    public static HrHeadcountPO toPO(HrHeadcount entity) {
        if (entity == null) {
            return null;
        }
        HrHeadcountPO po = new HrHeadcountPO();
        po.setId(entity.getId());
        po.setDeptId(entity.getDeptId());
        po.setPostId(entity.getPostId());
        po.setYear(entity.getYear());
        po.setCount(entity.getCount());
        po.setReason(entity.getReason());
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
