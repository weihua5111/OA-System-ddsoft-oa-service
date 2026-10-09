package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPartPO;

/**
 * 20261009-chenweihua
 * FeRsvPart 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvPartConverter {

    private FeRsvPartConverter() {
    }

    public static FeRsvPart toDomain(FeRsvPartPO po) {
        if (po == null) {
            return null;
        }
        FeRsvPart entity = new FeRsvPart();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setSpec(po.getSpec());
        entity.setUnit(po.getUnit());
        entity.setPrice(po.getPrice());
        entity.setStock(po.getStock());
        entity.setSource(po.getSource());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvPartPO toPO(FeRsvPart entity) {
        if (entity == null) {
            return null;
        }
        FeRsvPartPO po = new FeRsvPartPO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setSpec(entity.getSpec());
        po.setUnit(entity.getUnit());
        po.setPrice(entity.getPrice());
        po.setStock(entity.getStock());
        po.setSource(entity.getSource());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
