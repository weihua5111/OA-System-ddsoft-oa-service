package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;
import org.flowengine.reservation.infrastructure.persistence.FeRsvRecurringTemplatePO;

/**
 * 20261009-chenweihua
 * FeRsvRecurringTemplate 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvRecurringTemplateConverter {

    private FeRsvRecurringTemplateConverter() {
    }

    public static FeRsvRecurringTemplate toDomain(FeRsvRecurringTemplatePO po) {
        if (po == null) {
            return null;
        }
        FeRsvRecurringTemplate entity = new FeRsvRecurringTemplate();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setFreq(po.getFreq());
        entity.setWeekDays(po.getWeekDays());
        entity.setMonthDays(po.getMonthDays());
        entity.setRepeatCount(po.getRepeatCount());
        entity.setStartDate(po.getStartDate());
        entity.setEndDate(po.getEndDate());
        entity.setBaseSlotRuleId(po.getBaseSlotRuleId());
        entity.setApplicantType(po.getApplicantType());
        entity.setApplicantUserId(po.getApplicantUserId());
        entity.setExternalId(po.getExternalId());
        entity.setSkipConflict(po.getSkipConflict());
        entity.setLastGenerateDate(po.getLastGenerateDate());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvRecurringTemplatePO toPO(FeRsvRecurringTemplate entity) {
        if (entity == null) {
            return null;
        }
        FeRsvRecurringTemplatePO po = new FeRsvRecurringTemplatePO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setFreq(entity.getFreq());
        po.setWeekDays(entity.getWeekDays());
        po.setMonthDays(entity.getMonthDays());
        po.setRepeatCount(entity.getRepeatCount());
        po.setStartDate(entity.getStartDate());
        po.setEndDate(entity.getEndDate());
        po.setBaseSlotRuleId(entity.getBaseSlotRuleId());
        po.setApplicantType(entity.getApplicantType());
        po.setApplicantUserId(entity.getApplicantUserId());
        po.setExternalId(entity.getExternalId());
        po.setSkipConflict(entity.getSkipConflict());
        po.setLastGenerateDate(entity.getLastGenerateDate());
        po.setStatus(entity.getStatus());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
