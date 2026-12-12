package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrWorkExp;
import org.flowengine.infrastructure.hr.persistence.HrWorkExpPO;

/**
 * HrWorkExp 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrWorkExpConverter {

    private HrWorkExpConverter() {
    }

    public static HrWorkExp toDomain(HrWorkExpPO po) {
        if (po == null) {
            return null;
        }
        HrWorkExp entity = new HrWorkExp();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setCompany(po.getCompany());
        entity.setPosition(po.getPosition());
        entity.setStartDate(po.getStartDate());
        entity.setEndDate(po.getEndDate());
        entity.setDescription(po.getDescription());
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

    public static HrWorkExpPO toPO(HrWorkExp entity) {
        if (entity == null) {
            return null;
        }
        HrWorkExpPO po = new HrWorkExpPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setCompany(entity.getCompany());
        po.setPosition(entity.getPosition());
        po.setStartDate(entity.getStartDate());
        po.setEndDate(entity.getEndDate());
        po.setDescription(entity.getDescription());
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
