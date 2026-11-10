package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrCheckinPO;
import org.flowengine.okr.domain.entity.FeOkrCheckin;

/**
 * 20261010-chenweihua
 * FeOkrCheckin 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrCheckinConverter {

    private FeOkrCheckinConverter() {
    }

    public static FeOkrCheckin toDomain(FeOkrCheckinPO po) {
        if (po == null) {
            return null;
        }
        FeOkrCheckin entity = new FeOkrCheckin();
        entity.setId(po.getId());
        entity.setKeyResultId(po.getKeyResultId());
        entity.setPlanId(po.getPlanId());
        entity.setTaskId(po.getTaskId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setCycleWeek(po.getCycleWeek());
        entity.setGranularity(po.getGranularity());
        entity.setCheckinDate(po.getCheckinDate());
        entity.setCurrentValue(po.getCurrentValue());
        entity.setConfidence(po.getConfidence());
        entity.setProgressDesc(po.getProgressDesc());
        entity.setBlockerFlag(po.getBlockerFlag());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrCheckinPO toPO(FeOkrCheckin entity) {
        if (entity == null) {
            return null;
        }
        FeOkrCheckinPO po = new FeOkrCheckinPO();
        po.setId(entity.getId());
        po.setKeyResultId(entity.getKeyResultId());
        po.setPlanId(entity.getPlanId());
        po.setTaskId(entity.getTaskId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setCycleWeek(entity.getCycleWeek());
        po.setGranularity(entity.getGranularity());
        po.setCheckinDate(entity.getCheckinDate());
        po.setCurrentValue(entity.getCurrentValue());
        po.setConfidence(entity.getConfidence());
        po.setProgressDesc(entity.getProgressDesc());
        po.setBlockerFlag(entity.getBlockerFlag());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
