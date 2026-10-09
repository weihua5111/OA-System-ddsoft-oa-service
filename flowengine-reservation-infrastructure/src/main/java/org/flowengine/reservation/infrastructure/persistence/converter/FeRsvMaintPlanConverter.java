package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.infrastructure.persistence.FeRsvMaintPlanPO;

/**
 * 20261009-chenweihua
 * FeRsvMaintPlan 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvMaintPlanConverter {

    private FeRsvMaintPlanConverter() {
    }

    public static FeRsvMaintPlan toDomain(FeRsvMaintPlanPO po) {
        if (po == null) {
            return null;
        }
        FeRsvMaintPlan entity = new FeRsvMaintPlan();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setServiceId(po.getServiceId());
        entity.setAssetId(po.getAssetId());
        entity.setFreq(po.getFreq());
        entity.setWeekDays(po.getWeekDays());
        entity.setMonthDays(po.getMonthDays());
        entity.setGenerateAheadDays(po.getGenerateAheadDays());
        entity.setAssigneeRule(po.getAssigneeRule());
        entity.setAssigneeUserId(po.getAssigneeUserId());
        entity.setSkipIfExist(po.getSkipIfExist());
        entity.setLastGenerateTime(po.getLastGenerateTime());
        entity.setNextGenerateTime(po.getNextGenerateTime());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvMaintPlanPO toPO(FeRsvMaintPlan entity) {
        if (entity == null) {
            return null;
        }
        FeRsvMaintPlanPO po = new FeRsvMaintPlanPO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setServiceId(entity.getServiceId());
        po.setAssetId(entity.getAssetId());
        po.setFreq(entity.getFreq());
        po.setWeekDays(entity.getWeekDays());
        po.setMonthDays(entity.getMonthDays());
        po.setGenerateAheadDays(entity.getGenerateAheadDays());
        po.setAssigneeRule(entity.getAssigneeRule());
        po.setAssigneeUserId(entity.getAssigneeUserId());
        po.setSkipIfExist(entity.getSkipIfExist());
        po.setLastGenerateTime(entity.getLastGenerateTime());
        po.setNextGenerateTime(entity.getNextGenerateTime());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
