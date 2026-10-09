package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderDispatchPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderDispatch 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderDispatchConverter {

    private FeRsvOrderDispatchConverter() {
    }

    public static FeRsvOrderDispatch toDomain(FeRsvOrderDispatchPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderDispatch entity = new FeRsvOrderDispatch();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setSeq(po.getSeq());
        entity.setRuleId(po.getRuleId());
        entity.setFromUserId(po.getFromUserId());
        entity.setDispatchMode(po.getDispatchMode());
        entity.setStrategy(po.getStrategy());
        entity.setToResourceId(po.getToResourceId());
        entity.setToUserId(po.getToUserId());
        entity.setHitTrace(po.getHitTrace());
        entity.setReason(po.getReason());
        entity.setDispatchTime(po.getDispatchTime());
        entity.setAcceptStatus(po.getAcceptStatus());
        entity.setAcceptTime(po.getAcceptTime());
        entity.setRejectReason(po.getRejectReason());
        return entity;
    }

    public static FeRsvOrderDispatchPO toPO(FeRsvOrderDispatch entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderDispatchPO po = new FeRsvOrderDispatchPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setSeq(entity.getSeq());
        po.setRuleId(entity.getRuleId());
        po.setFromUserId(entity.getFromUserId());
        po.setDispatchMode(entity.getDispatchMode());
        po.setStrategy(entity.getStrategy());
        po.setToResourceId(entity.getToResourceId());
        po.setToUserId(entity.getToUserId());
        po.setHitTrace(entity.getHitTrace());
        po.setReason(entity.getReason());
        po.setDispatchTime(entity.getDispatchTime());
        po.setAcceptStatus(entity.getAcceptStatus());
        po.setAcceptTime(entity.getAcceptTime());
        po.setRejectReason(entity.getRejectReason());
        return po;
    }
}
