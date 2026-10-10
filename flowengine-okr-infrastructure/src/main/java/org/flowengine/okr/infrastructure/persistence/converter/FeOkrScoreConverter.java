package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrScorePO;
import org.flowengine.okr.domain.entity.FeOkrScore;

/**
 * 20261010-chenweihua
 * FeOkrScore 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrScoreConverter {

    private FeOkrScoreConverter() {
    }

    public static FeOkrScore toDomain(FeOkrScorePO po) {
        if (po == null) {
            return null;
        }
        FeOkrScore entity = new FeOkrScore();
        entity.setId(po.getId());
        entity.setCycleId(po.getCycleId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setKeyResultId(po.getKeyResultId());
        entity.setTargetType(po.getTargetType());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setSuggestScore(po.getSuggestScore());
        entity.setFinalScore(po.getFinalScore());
        entity.setScoreLevel(po.getScoreLevel());
        entity.setScoreBasis(po.getScoreBasis());
        entity.setAdjustReason(po.getAdjustReason());
        entity.setLockedFlag(po.getLockedFlag());
        entity.setLockTime(po.getLockTime());
        entity.setScorerId(po.getScorerId());
        entity.setScoreTime(po.getScoreTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrScorePO toPO(FeOkrScore entity) {
        if (entity == null) {
            return null;
        }
        FeOkrScorePO po = new FeOkrScorePO();
        po.setId(entity.getId());
        po.setCycleId(entity.getCycleId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setKeyResultId(entity.getKeyResultId());
        po.setTargetType(entity.getTargetType());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setSuggestScore(entity.getSuggestScore());
        po.setFinalScore(entity.getFinalScore());
        po.setScoreLevel(entity.getScoreLevel());
        po.setScoreBasis(entity.getScoreBasis());
        po.setAdjustReason(entity.getAdjustReason());
        po.setLockedFlag(entity.getLockedFlag());
        po.setLockTime(entity.getLockTime());
        po.setScorerId(entity.getScorerId());
        po.setScoreTime(entity.getScoreTime());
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
