package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlaPolicyPO;

/**
 * 20261009-chenweihua
 * FeRsvSlaPolicy 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvSlaPolicyConverter {

    private FeRsvSlaPolicyConverter() {
    }

    public static FeRsvSlaPolicy toDomain(FeRsvSlaPolicyPO po) {
        if (po == null) {
            return null;
        }
        FeRsvSlaPolicy entity = new FeRsvSlaPolicy();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setCode(po.getCode());
        entity.setServiceId(po.getServiceId());
        entity.setPriority(po.getPriority());
        entity.setFirstResponseMin(po.getFirstResponseMin());
        entity.setResolveMin(po.getResolveMin());
        entity.setClockType(po.getClockType());
        entity.setBusinessHourOnly(po.getBusinessHourOnly());
        entity.setWarnRatio(po.getWarnRatio());
        entity.setWarnTo(po.getWarnTo());
        entity.setEscalateTo(po.getEscalateTo());
        entity.setSuspendOnWait(po.getSuspendOnWait());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvSlaPolicyPO toPO(FeRsvSlaPolicy entity) {
        if (entity == null) {
            return null;
        }
        FeRsvSlaPolicyPO po = new FeRsvSlaPolicyPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setCode(entity.getCode());
        po.setServiceId(entity.getServiceId());
        po.setPriority(entity.getPriority());
        po.setFirstResponseMin(entity.getFirstResponseMin());
        po.setResolveMin(entity.getResolveMin());
        po.setClockType(entity.getClockType());
        po.setBusinessHourOnly(entity.getBusinessHourOnly());
        po.setWarnRatio(entity.getWarnRatio());
        po.setWarnTo(entity.getWarnTo());
        po.setEscalateTo(entity.getEscalateTo());
        po.setSuspendOnWait(entity.getSuspendOnWait());
        po.setStatus(entity.getStatus());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
