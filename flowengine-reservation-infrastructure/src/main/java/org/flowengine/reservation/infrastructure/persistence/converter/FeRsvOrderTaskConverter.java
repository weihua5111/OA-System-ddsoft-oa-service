package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderTask;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderTaskPO;

/**
 * 20261009-chenweihua
 * FeRsvOrderTask 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderTaskConverter {

    private FeRsvOrderTaskConverter() {
    }

    public static FeRsvOrderTask toDomain(FeRsvOrderTaskPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderTask entity = new FeRsvOrderTask();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setTaskType(po.getTaskType());
        entity.setAssigneeId(po.getAssigneeId());
        entity.setAssigneeName(po.getAssigneeName());
        entity.setStatus(po.getStatus());
        entity.setDueTime(po.getDueTime());
        entity.setHandleTime(po.getHandleTime());
        entity.setHandleResult(po.getHandleResult());
        entity.setOpinion(po.getOpinion());
        entity.setUrgeCount(po.getUrgeCount());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvOrderTaskPO toPO(FeRsvOrderTask entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderTaskPO po = new FeRsvOrderTaskPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setTaskType(entity.getTaskType());
        po.setAssigneeId(entity.getAssigneeId());
        po.setAssigneeName(entity.getAssigneeName());
        po.setStatus(entity.getStatus());
        po.setDueTime(entity.getDueTime());
        po.setHandleTime(entity.getHandleTime());
        po.setHandleResult(entity.getHandleResult());
        po.setOpinion(entity.getOpinion());
        po.setUrgeCount(entity.getUrgeCount());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
