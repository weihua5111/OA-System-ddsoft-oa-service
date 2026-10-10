package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrChangeLogPO;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;

/**
 * 20261010-chenweihua
 * FeOkrChangeLog 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrChangeLogConverter {

    private FeOkrChangeLogConverter() {
    }

    public static FeOkrChangeLog toDomain(FeOkrChangeLogPO po) {
        if (po == null) {
            return null;
        }
        FeOkrChangeLog entity = new FeOkrChangeLog();
        entity.setId(po.getId());
        entity.setCycleId(po.getCycleId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setAction(po.getAction());
        entity.setFieldName(po.getFieldName());
        entity.setBeforeValue(po.getBeforeValue());
        entity.setAfterValue(po.getAfterValue());
        entity.setChangeReason(po.getChangeReason());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrChangeLogPO toPO(FeOkrChangeLog entity) {
        if (entity == null) {
            return null;
        }
        FeOkrChangeLogPO po = new FeOkrChangeLogPO();
        po.setId(entity.getId());
        po.setCycleId(entity.getCycleId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setAction(entity.getAction());
        po.setFieldName(entity.getFieldName());
        po.setBeforeValue(entity.getBeforeValue());
        po.setAfterValue(entity.getAfterValue());
        po.setChangeReason(entity.getChangeReason());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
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
