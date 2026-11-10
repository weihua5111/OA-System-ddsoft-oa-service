package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrKeyResultPO;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;

/**
 * 20261010-chenweihua
 * FeOkrKeyResult 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrKeyResultConverter {

    private FeOkrKeyResultConverter() {
    }

    public static FeOkrKeyResult toDomain(FeOkrKeyResultPO po) {
        if (po == null) {
            return null;
        }
        FeOkrKeyResult entity = new FeOkrKeyResult();
        entity.setId(po.getId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setKrNo(po.getKrNo());
        entity.setTitle(po.getTitle());
        entity.setDescription(po.getDescription());
        entity.setAttachJson(po.getAttachJson());
        entity.setMetricType(po.getMetricType());
        entity.setKrType(po.getKrType());
        entity.setDirection(po.getDirection());
        entity.setUnit(po.getUnit());
        entity.setStartValue(po.getStartValue());
        entity.setTargetValue(po.getTargetValue());
        entity.setCurrentValue(po.getCurrentValue());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setWeight(po.getWeight());
        entity.setConfidence(po.getConfidence());
        entity.setProgress(po.getProgress());
        entity.setScore(po.getScore());
        entity.setStatus(po.getStatus());
        entity.setSortOrder(po.getSortOrder());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrKeyResultPO toPO(FeOkrKeyResult entity) {
        if (entity == null) {
            return null;
        }
        FeOkrKeyResultPO po = new FeOkrKeyResultPO();
        po.setId(entity.getId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setKrNo(entity.getKrNo());
        po.setTitle(entity.getTitle());
        po.setDescription(entity.getDescription());
        po.setAttachJson(entity.getAttachJson());
        po.setMetricType(entity.getMetricType());
        po.setKrType(entity.getKrType());
        po.setDirection(entity.getDirection());
        po.setUnit(entity.getUnit());
        po.setStartValue(entity.getStartValue());
        po.setTargetValue(entity.getTargetValue());
        po.setCurrentValue(entity.getCurrentValue());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setWeight(entity.getWeight());
        po.setConfidence(entity.getConfidence());
        po.setProgress(entity.getProgress());
        po.setScore(entity.getScore());
        po.setStatus(entity.getStatus());
        po.setSortOrder(entity.getSortOrder());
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
