package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderTrace;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderTracePO;

/**
 * 20261009-chenweihua
 * FeRsvOrderTrace 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderTraceConverter {

    private FeRsvOrderTraceConverter() {
    }

    public static FeRsvOrderTrace toDomain(FeRsvOrderTracePO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderTrace entity = new FeRsvOrderTrace();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setStepNo(po.getStepNo());
        entity.setAction(po.getAction());
        entity.setFromStatus(po.getFromStatus());
        entity.setToStatus(po.getToStatus());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setOperatorRole(po.getOperatorRole());
        entity.setReason(po.getReason());
        entity.setExtra(po.getExtra());
        entity.setIpAddr(po.getIpAddr());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    public static FeRsvOrderTracePO toPO(FeRsvOrderTrace entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderTracePO po = new FeRsvOrderTracePO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setStepNo(entity.getStepNo());
        po.setAction(entity.getAction());
        po.setFromStatus(entity.getFromStatus());
        po.setToStatus(entity.getToStatus());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setOperatorRole(entity.getOperatorRole());
        po.setReason(entity.getReason());
        po.setExtra(entity.getExtra());
        po.setIpAddr(entity.getIpAddr());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }
}
