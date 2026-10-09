package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderConfirm;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderConfirmPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderConfirm 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderConfirmConverter {

    private FeRsvOrderConfirmConverter() {
    }

    public static FeRsvOrderConfirm toDomain(FeRsvOrderConfirmPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderConfirm entity = new FeRsvOrderConfirm();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setConfirmType(po.getConfirmType());
        entity.setConfirmResult(po.getConfirmResult());
        entity.setOperatorId(po.getOperatorId());
        entity.setOpinion(po.getOpinion());
        entity.setConfirmTime(po.getConfirmTime());
        return entity;
    }

    public static FeRsvOrderConfirmPO toPO(FeRsvOrderConfirm entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderConfirmPO po = new FeRsvOrderConfirmPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setConfirmType(entity.getConfirmType());
        po.setConfirmResult(entity.getConfirmResult());
        po.setOperatorId(entity.getOperatorId());
        po.setOpinion(entity.getOpinion());
        po.setConfirmTime(entity.getConfirmTime());
        return po;
    }
}
