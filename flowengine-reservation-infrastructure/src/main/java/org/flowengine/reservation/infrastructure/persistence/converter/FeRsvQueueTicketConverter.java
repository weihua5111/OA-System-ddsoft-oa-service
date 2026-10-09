package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvQueueTicket;
import org.flowengine.reservation.infrastructure.persistence.FeRsvQueueTicketPO;

/**
 * 20261009-chenweihua
 * FeRsvQueueTicket 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvQueueTicketConverter {

    private FeRsvQueueTicketConverter() {
    }

    public static FeRsvQueueTicket toDomain(FeRsvQueueTicketPO po) {
        if (po == null) {
            return null;
        }
        FeRsvQueueTicket entity = new FeRsvQueueTicket();
        entity.setId(po.getId());
        entity.setTicketNo(po.getTicketNo());
        entity.setBizForm(po.getBizForm());
        entity.setOrderId(po.getOrderId());
        entity.setResourceId(po.getResourceId());
        entity.setQueueType(po.getQueueType());
        entity.setWindowId(po.getWindowId());
        entity.setCallCount(po.getCallCount());
        entity.setCalledTime(po.getCalledTime());
        entity.setStatus(po.getStatus());
        entity.setPassedPolicy(po.getPassedPolicy());
        entity.setStatusLabelsSnapshot(po.getStatusLabelsSnapshot());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvQueueTicketPO toPO(FeRsvQueueTicket entity) {
        if (entity == null) {
            return null;
        }
        FeRsvQueueTicketPO po = new FeRsvQueueTicketPO();
        po.setId(entity.getId());
        po.setTicketNo(entity.getTicketNo());
        po.setBizForm(entity.getBizForm());
        po.setOrderId(entity.getOrderId());
        po.setResourceId(entity.getResourceId());
        po.setQueueType(entity.getQueueType());
        po.setWindowId(entity.getWindowId());
        po.setCallCount(entity.getCallCount());
        po.setCalledTime(entity.getCalledTime());
        po.setStatus(entity.getStatus());
        po.setPassedPolicy(entity.getPassedPolicy());
        po.setStatusLabelsSnapshot(entity.getStatusLabelsSnapshot());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
