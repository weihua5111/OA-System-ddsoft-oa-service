package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourceLeavePO;

/**
 * 20261009-chenweihua
 * FeRsvResourceLeave 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvResourceLeaveConverter {

    private FeRsvResourceLeaveConverter() {
    }

    public static FeRsvResourceLeave toDomain(FeRsvResourceLeavePO po) {
        if (po == null) {
            return null;
        }
        FeRsvResourceLeave entity = new FeRsvResourceLeave();
        entity.setId(po.getId());
        entity.setResourceId(po.getResourceId());
        entity.setLeaveType(po.getLeaveType());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setApproveBy(po.getApproveBy());
        entity.setApproveTime(po.getApproveTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvResourceLeavePO toPO(FeRsvResourceLeave entity) {
        if (entity == null) {
            return null;
        }
        FeRsvResourceLeavePO po = new FeRsvResourceLeavePO();
        po.setId(entity.getId());
        po.setResourceId(entity.getResourceId());
        po.setLeaveType(entity.getLeaveType());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setApproveBy(entity.getApproveBy());
        po.setApproveTime(entity.getApproveTime());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
