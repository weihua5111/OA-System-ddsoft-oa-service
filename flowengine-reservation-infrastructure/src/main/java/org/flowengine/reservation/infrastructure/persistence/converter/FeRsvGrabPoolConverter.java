package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvGrabPool;
import org.flowengine.reservation.infrastructure.persistence.FeRsvGrabPoolPO;

/**
 * 20261009-chenweihua
 * FeRsvGrabPool 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvGrabPoolConverter {

    private FeRsvGrabPoolConverter() {
    }

    public static FeRsvGrabPool toDomain(FeRsvGrabPoolPO po) {
        if (po == null) {
            return null;
        }
        FeRsvGrabPool entity = new FeRsvGrabPool();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setServiceId(po.getServiceId());
        entity.setBizForm(po.getBizForm());
        entity.setEnterPoolTime(po.getEnterPoolTime());
        entity.setGrabDeadline(po.getGrabDeadline());
        entity.setClaimedBy(po.getClaimedBy());
        entity.setClaimedTime(po.getClaimedTime());
        entity.setMaxPerPerson(po.getMaxPerPerson());
        entity.setStatus(po.getStatus());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvGrabPoolPO toPO(FeRsvGrabPool entity) {
        if (entity == null) {
            return null;
        }
        FeRsvGrabPoolPO po = new FeRsvGrabPoolPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setServiceId(entity.getServiceId());
        po.setBizForm(entity.getBizForm());
        po.setEnterPoolTime(entity.getEnterPoolTime());
        po.setGrabDeadline(entity.getGrabDeadline());
        po.setClaimedBy(entity.getClaimedBy());
        po.setClaimedTime(entity.getClaimedTime());
        po.setMaxPerPerson(entity.getMaxPerPerson());
        po.setStatus(entity.getStatus());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
