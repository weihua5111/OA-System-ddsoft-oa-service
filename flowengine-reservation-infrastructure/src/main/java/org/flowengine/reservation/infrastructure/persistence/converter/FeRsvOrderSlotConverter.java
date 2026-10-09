package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderSlot;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderSlotPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderSlot 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderSlotConverter {

    private FeRsvOrderSlotConverter() {
    }

    public static FeRsvOrderSlot toDomain(FeRsvOrderSlotPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderSlot entity = new FeRsvOrderSlot();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setSlotId(po.getSlotId());
        entity.setResourceId(po.getResourceId());
        entity.setSlotDate(po.getSlotDate());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setQuantity(po.getQuantity());
        return entity;
    }

    public static FeRsvOrderSlotPO toPO(FeRsvOrderSlot entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderSlotPO po = new FeRsvOrderSlotPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setSlotId(entity.getSlotId());
        po.setResourceId(entity.getResourceId());
        po.setSlotDate(entity.getSlotDate());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setQuantity(entity.getQuantity());
        return po;
    }
}
