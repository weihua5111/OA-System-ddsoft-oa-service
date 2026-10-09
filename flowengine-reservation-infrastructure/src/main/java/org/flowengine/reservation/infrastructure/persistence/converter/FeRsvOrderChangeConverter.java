package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderChange;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderChangePO;

/**
 * 20261009-chenweihua
 * FeRsvOrderChange 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderChangeConverter {

    private FeRsvOrderChangeConverter() {
    }

    public static FeRsvOrderChange toDomain(FeRsvOrderChangePO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderChange entity = new FeRsvOrderChange();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setChangeType(po.getChangeType());
        entity.setOldStartTime(po.getOldStartTime());
        entity.setOldEndTime(po.getOldEndTime());
        entity.setNewStartTime(po.getNewStartTime());
        entity.setNewEndTime(po.getNewEndTime());
        entity.setOldProviderId(po.getOldProviderId());
        entity.setNewProviderId(po.getNewProviderId());
        entity.setReason(po.getReason());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorRole(po.getOperatorRole());
        return entity;
    }

    public static FeRsvOrderChangePO toPO(FeRsvOrderChange entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderChangePO po = new FeRsvOrderChangePO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setChangeType(entity.getChangeType());
        po.setOldStartTime(entity.getOldStartTime());
        po.setOldEndTime(entity.getOldEndTime());
        po.setNewStartTime(entity.getNewStartTime());
        po.setNewEndTime(entity.getNewEndTime());
        po.setOldProviderId(entity.getOldProviderId());
        po.setNewProviderId(entity.getNewProviderId());
        po.setReason(entity.getReason());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorRole(entity.getOperatorRole());
        return po;
    }
}
