package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvServiceResult;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceResultPO;

/**
 * 20261009-chenweihua
 * FeRsvServiceResult 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceResultConverter {

    private FeRsvServiceResultConverter() {
    }

    public static FeRsvServiceResult toDomain(FeRsvServiceResultPO po) {
        if (po == null) {
            return null;
        }
        FeRsvServiceResult entity = new FeRsvServiceResult();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setResultType(po.getResultType());
        entity.setResultSummary(po.getResultSummary());
        entity.setResultDetail(po.getResultDetail());
        entity.setCostAmount(po.getCostAmount());
        entity.setDurationMinutes(po.getDurationMinutes());
        entity.setAttachmentCount(po.getAttachmentCount());
        entity.setSignRequired(po.getSignRequired());
        entity.setSignName(po.getSignName());
        entity.setSignTime(po.getSignTime());
        entity.setConfirmBy(po.getConfirmBy());
        entity.setConfirmTime(po.getConfirmTime());
        entity.setConfirmStatus(po.getConfirmStatus());
        entity.setRejectReason(po.getRejectReason());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServiceResultPO toPO(FeRsvServiceResult entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServiceResultPO po = new FeRsvServiceResultPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setResultType(entity.getResultType());
        po.setResultSummary(entity.getResultSummary());
        po.setResultDetail(entity.getResultDetail());
        po.setCostAmount(entity.getCostAmount());
        po.setDurationMinutes(entity.getDurationMinutes());
        po.setAttachmentCount(entity.getAttachmentCount());
        po.setSignRequired(entity.getSignRequired());
        po.setSignName(entity.getSignName());
        po.setSignTime(entity.getSignTime());
        po.setConfirmBy(entity.getConfirmBy());
        po.setConfirmTime(entity.getConfirmTime());
        po.setConfirmStatus(entity.getConfirmStatus());
        po.setRejectReason(entity.getRejectReason());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
