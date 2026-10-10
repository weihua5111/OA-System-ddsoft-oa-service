package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrReviewPO;
import org.flowengine.okr.domain.entity.FeOkrReview;

/**
 * 20261010-chenweihua
 * FeOkrReview 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrReviewConverter {

    private FeOkrReviewConverter() {
    }

    public static FeOkrReview toDomain(FeOkrReviewPO po) {
        if (po == null) {
            return null;
        }
        FeOkrReview entity = new FeOkrReview();
        entity.setId(po.getId());
        entity.setCycleId(po.getCycleId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setDeptId(po.getDeptId());
        entity.setTitle(po.getTitle());
        entity.setSummary(po.getSummary());
        entity.setGoodPoints(po.getGoodPoints());
        entity.setBadPoints(po.getBadPoints());
        entity.setLearnings(po.getLearnings());
        entity.setNextActions(po.getNextActions());
        entity.setOwnerId(po.getOwnerId());
        entity.setStatus(po.getStatus());
        entity.setIsShared(po.getIsShared());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrReviewPO toPO(FeOkrReview entity) {
        if (entity == null) {
            return null;
        }
        FeOkrReviewPO po = new FeOkrReviewPO();
        po.setId(entity.getId());
        po.setCycleId(entity.getCycleId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setDeptId(entity.getDeptId());
        po.setTitle(entity.getTitle());
        po.setSummary(entity.getSummary());
        po.setGoodPoints(entity.getGoodPoints());
        po.setBadPoints(entity.getBadPoints());
        po.setLearnings(entity.getLearnings());
        po.setNextActions(entity.getNextActions());
        po.setOwnerId(entity.getOwnerId());
        po.setStatus(entity.getStatus());
        po.setIsShared(entity.getIsShared());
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
