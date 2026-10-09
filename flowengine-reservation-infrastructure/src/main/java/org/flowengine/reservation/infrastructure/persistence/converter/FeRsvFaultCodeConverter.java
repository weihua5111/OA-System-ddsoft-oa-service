package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvFaultCode;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFaultCodePO;

/**
 * 20261009-chenweihua
 * FeRsvFaultCode 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvFaultCodeConverter {

    private FeRsvFaultCodeConverter() {
    }

    public static FeRsvFaultCode toDomain(FeRsvFaultCodePO po) {
        if (po == null) {
            return null;
        }
        FeRsvFaultCode entity = new FeRsvFaultCode();
        entity.setId(po.getId());
        entity.setParentId(po.getParentId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setDefaultSlaId(po.getDefaultSlaId());
        entity.setHint(po.getHint());
        entity.setSort(po.getSort());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvFaultCodePO toPO(FeRsvFaultCode entity) {
        if (entity == null) {
            return null;
        }
        FeRsvFaultCodePO po = new FeRsvFaultCodePO();
        po.setId(entity.getId());
        po.setParentId(entity.getParentId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setDefaultSlaId(entity.getDefaultSlaId());
        po.setHint(entity.getHint());
        po.setSort(entity.getSort());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
