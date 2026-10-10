package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrCyclePO;
import org.flowengine.okr.domain.entity.FeOkrCycle;

/**
 * 20261010-chenweihua
 * FeOkrCycle 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrCycleConverter {

    private FeOkrCycleConverter() {
    }

    public static FeOkrCycle toDomain(FeOkrCyclePO po) {
        if (po == null) {
            return null;
        }
        FeOkrCycle entity = new FeOkrCycle();
        entity.setId(po.getId());
        entity.setCycleName(po.getCycleName());
        entity.setCycleCode(po.getCycleCode());
        entity.setCycleType(po.getCycleType());
        entity.setStartDate(po.getStartDate());
        entity.setEndDate(po.getEndDate());
        entity.setWeekCount(po.getWeekCount());
        entity.setStatus(po.getStatus());
        entity.setIsCurrent(po.getIsCurrent());
        entity.setDeptId(po.getDeptId());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrCyclePO toPO(FeOkrCycle entity) {
        if (entity == null) {
            return null;
        }
        FeOkrCyclePO po = new FeOkrCyclePO();
        po.setId(entity.getId());
        po.setCycleName(entity.getCycleName());
        po.setCycleCode(entity.getCycleCode());
        po.setCycleType(entity.getCycleType());
        po.setStartDate(entity.getStartDate());
        po.setEndDate(entity.getEndDate());
        po.setWeekCount(entity.getWeekCount());
        po.setStatus(entity.getStatus());
        po.setIsCurrent(entity.getIsCurrent());
        po.setDeptId(entity.getDeptId());
        po.setRemark(entity.getRemark());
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
