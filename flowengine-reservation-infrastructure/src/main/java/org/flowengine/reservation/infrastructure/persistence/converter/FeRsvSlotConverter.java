package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvSlot;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotPO;

/**
 * 20261009-chenweihua
 * FeRsvSlot 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvSlotConverter {

    private FeRsvSlotConverter() {
    }

    public static FeRsvSlot toDomain(FeRsvSlotPO po) {
        if (po == null) {
            return null;
        }
        FeRsvSlot entity = new FeRsvSlot();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setSlotDate(po.getSlotDate());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setSessionName(po.getSessionName());
        entity.setCapacity(po.getCapacity());
        entity.setBookedCount(po.getBookedCount());
        entity.setLockedCount(po.getLockedCount());
        entity.setWaitlistCount(po.getWaitlistCount());
        entity.setStatus(po.getStatus());
        entity.setVersion(po.getVersion());
        entity.setGenSource(po.getGenSource());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvSlotPO toPO(FeRsvSlot entity) {
        if (entity == null) {
            return null;
        }
        FeRsvSlotPO po = new FeRsvSlotPO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setSlotDate(entity.getSlotDate());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setSessionName(entity.getSessionName());
        po.setCapacity(entity.getCapacity());
        po.setBookedCount(entity.getBookedCount());
        po.setLockedCount(entity.getLockedCount());
        po.setWaitlistCount(entity.getWaitlistCount());
        po.setStatus(entity.getStatus());
        po.setVersion(entity.getVersion());
        po.setGenSource(entity.getGenSource());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
