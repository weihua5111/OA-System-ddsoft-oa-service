package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotExceptionPO;

/**
 * 20261009-chenweihua
 * FeRsvSlotException 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvSlotExceptionConverter {

    private FeRsvSlotExceptionConverter() {
    }

    public static FeRsvSlotException toDomain(FeRsvSlotExceptionPO po) {
        if (po == null) {
            return null;
        }
        FeRsvSlotException entity = new FeRsvSlotException();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setExceptionDate(po.getExceptionDate());
        entity.setExceptionType(po.getExceptionType());
        entity.setTimeFrom(po.getTimeFrom());
        entity.setTimeTo(po.getTimeTo());
        entity.setCapacity(po.getCapacity());
        entity.setReason(po.getReason());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvSlotExceptionPO toPO(FeRsvSlotException entity) {
        if (entity == null) {
            return null;
        }
        FeRsvSlotExceptionPO po = new FeRsvSlotExceptionPO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setExceptionDate(entity.getExceptionDate());
        po.setExceptionType(entity.getExceptionType());
        po.setTimeFrom(entity.getTimeFrom());
        po.setTimeTo(entity.getTimeTo());
        po.setCapacity(entity.getCapacity());
        po.setReason(entity.getReason());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
