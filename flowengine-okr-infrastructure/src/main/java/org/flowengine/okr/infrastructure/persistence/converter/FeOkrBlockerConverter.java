package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrBlockerPO;
import org.flowengine.okr.domain.entity.FeOkrBlocker;

/**
 * 20261010-chenweihua
 * FeOkrBlocker 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrBlockerConverter {

    private FeOkrBlockerConverter() {
    }

    public static FeOkrBlocker toDomain(FeOkrBlockerPO po) {
        if (po == null) {
            return null;
        }
        FeOkrBlocker entity = new FeOkrBlocker();
        entity.setId(po.getId());
        entity.setKeyResultId(po.getKeyResultId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setTitle(po.getTitle());
        entity.setDescription(po.getDescription());
        entity.setBlockerType(po.getBlockerType());
        entity.setSeverity(po.getSeverity());
        entity.setStatus(po.getStatus());
        entity.setEscalated(po.getEscalated());
        entity.setEscalateTo(po.getEscalateTo());
        entity.setEscalateTime(po.getEscalateTime());
        entity.setResolveDesc(po.getResolveDesc());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setDueDate(po.getDueDate());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrBlockerPO toPO(FeOkrBlocker entity) {
        if (entity == null) {
            return null;
        }
        FeOkrBlockerPO po = new FeOkrBlockerPO();
        po.setId(entity.getId());
        po.setKeyResultId(entity.getKeyResultId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setTitle(entity.getTitle());
        po.setDescription(entity.getDescription());
        po.setBlockerType(entity.getBlockerType());
        po.setSeverity(entity.getSeverity());
        po.setStatus(entity.getStatus());
        po.setEscalated(entity.getEscalated());
        po.setEscalateTo(entity.getEscalateTo());
        po.setEscalateTime(entity.getEscalateTime());
        po.setResolveDesc(entity.getResolveDesc());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setDueDate(entity.getDueDate());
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
