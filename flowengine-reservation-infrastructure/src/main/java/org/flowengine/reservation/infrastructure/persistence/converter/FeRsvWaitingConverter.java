package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvWaiting;
import org.flowengine.reservation.infrastructure.persistence.FeRsvWaitingPO;

/**
 * 20261009-chenweihua
 * FeRsvWaiting 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvWaitingConverter {

    private FeRsvWaitingConverter() {
    }

    public static FeRsvWaiting toDomain(FeRsvWaitingPO po) {
        if (po == null) {
            return null;
        }
        FeRsvWaiting entity = new FeRsvWaiting();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setResourceId(po.getResourceId());
        entity.setSlotId(po.getSlotId());
        entity.setUserId(po.getUserId());
        entity.setDeptId(po.getDeptId());
        entity.setSeq(po.getSeq());
        entity.setStatus(po.getStatus());
        entity.setOfferTime(po.getOfferTime());
        entity.setOfferExpireTime(po.getOfferExpireTime());
        entity.setNotifyCount(po.getNotifyCount());
        entity.setOrderId(po.getOrderId());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvWaitingPO toPO(FeRsvWaiting entity) {
        if (entity == null) {
            return null;
        }
        FeRsvWaitingPO po = new FeRsvWaitingPO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setResourceId(entity.getResourceId());
        po.setSlotId(entity.getSlotId());
        po.setUserId(entity.getUserId());
        po.setDeptId(entity.getDeptId());
        po.setSeq(entity.getSeq());
        po.setStatus(entity.getStatus());
        po.setOfferTime(entity.getOfferTime());
        po.setOfferExpireTime(entity.getOfferExpireTime());
        po.setNotifyCount(entity.getNotifyCount());
        po.setOrderId(entity.getOrderId());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
