package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderReview;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderReviewPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderReview 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderReviewConverter {

    private FeRsvOrderReviewConverter() {
    }

    public static FeRsvOrderReview toDomain(FeRsvOrderReviewPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderReview entity = new FeRsvOrderReview();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setEvaluatorId(po.getEvaluatorId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setOverallScore(po.getOverallScore());
        entity.setScores(po.getScores());
        entity.setTags(po.getTags());
        entity.setContent(po.getContent());
        entity.setIsAnonymous(po.getIsAnonymous());
        entity.setReplyContent(po.getReplyContent());
        entity.setReplyBy(po.getReplyBy());
        entity.setReplyTime(po.getReplyTime());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvOrderReviewPO toPO(FeRsvOrderReview entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderReviewPO po = new FeRsvOrderReviewPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setEvaluatorId(entity.getEvaluatorId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setOverallScore(entity.getOverallScore());
        po.setScores(entity.getScores());
        po.setTags(entity.getTags());
        po.setContent(entity.getContent());
        po.setIsAnonymous(entity.getIsAnonymous());
        po.setReplyContent(entity.getReplyContent());
        po.setReplyBy(entity.getReplyBy());
        po.setReplyTime(entity.getReplyTime());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
