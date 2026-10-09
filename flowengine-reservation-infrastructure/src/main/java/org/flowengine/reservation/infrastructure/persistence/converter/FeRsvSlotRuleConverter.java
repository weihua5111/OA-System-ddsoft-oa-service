package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotRulePO;

/**
 * 20261009-chenweihua
 * FeRsvSlotRule 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvSlotRuleConverter {

    private FeRsvSlotRuleConverter() {
    }

    public static FeRsvSlotRule toDomain(FeRsvSlotRulePO po) {
        if (po == null) {
            return null;
        }
        FeRsvSlotRule entity = new FeRsvSlotRule();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setRuleName(po.getRuleName());
        entity.setWeekDay(po.getWeekDay());
        entity.setWeekdays(po.getWeekdays());
        entity.setDateFrom(po.getDateFrom());
        entity.setDateTo(po.getDateTo());
        entity.setTimeFrom(po.getTimeFrom());
        entity.setTimeTo(po.getTimeTo());
        entity.setSlotMinutes(po.getSlotMinutes());
        entity.setSlotLengthMin(po.getSlotLengthMin());
        entity.setIntervalMin(po.getIntervalMin());
        entity.setSessions(po.getSessions());
        entity.setCapacity(po.getCapacity());
        entity.setRepeatWhen(po.getRepeatWhen());
        entity.setPriority(po.getPriority());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvSlotRulePO toPO(FeRsvSlotRule entity) {
        if (entity == null) {
            return null;
        }
        FeRsvSlotRulePO po = new FeRsvSlotRulePO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setRuleName(entity.getRuleName());
        po.setWeekDay(entity.getWeekDay());
        po.setWeekdays(entity.getWeekdays());
        po.setDateFrom(entity.getDateFrom());
        po.setDateTo(entity.getDateTo());
        po.setTimeFrom(entity.getTimeFrom());
        po.setTimeTo(entity.getTimeTo());
        po.setSlotMinutes(entity.getSlotMinutes());
        po.setSlotLengthMin(entity.getSlotLengthMin());
        po.setIntervalMin(entity.getIntervalMin());
        po.setSessions(entity.getSessions());
        po.setCapacity(entity.getCapacity());
        po.setRepeatWhen(entity.getRepeatWhen());
        po.setPriority(entity.getPriority());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
