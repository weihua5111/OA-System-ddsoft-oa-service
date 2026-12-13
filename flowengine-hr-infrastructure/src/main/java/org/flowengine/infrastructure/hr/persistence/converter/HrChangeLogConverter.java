package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.infrastructure.hr.persistence.HrChangeLogPO;

/**
 * HrChangeLog 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrChangeLogConverter {

    private HrChangeLogConverter() {
    }

    public static HrChangeLog toDomain(HrChangeLogPO po) {
        if (po == null) {
            return null;
        }
        HrChangeLog entity = new HrChangeLog();
        entity.setId(po.getId());
        entity.setEntity(po.getEntity());
        entity.setEntityId(po.getEntityId());
        entity.setEntityName(po.getEntityName());
        entity.setField(po.getField());
        entity.setBeforeValue(po.getBeforeValue());
        entity.setAfterValue(po.getAfterValue());
        entity.setSourceDoc(po.getSourceDoc());
        entity.setOperator(po.getOperator());
        entity.setIp(po.getIp());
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

    public static HrChangeLogPO toPO(HrChangeLog entity) {
        if (entity == null) {
            return null;
        }
        HrChangeLogPO po = new HrChangeLogPO();
        po.setId(entity.getId());
        po.setEntity(entity.getEntity());
        po.setEntityId(entity.getEntityId());
        po.setEntityName(entity.getEntityName());
        po.setField(entity.getField());
        po.setBeforeValue(entity.getBeforeValue());
        po.setAfterValue(entity.getAfterValue());
        po.setSourceDoc(entity.getSourceDoc());
        po.setOperator(entity.getOperator());
        po.setIp(entity.getIp());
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
