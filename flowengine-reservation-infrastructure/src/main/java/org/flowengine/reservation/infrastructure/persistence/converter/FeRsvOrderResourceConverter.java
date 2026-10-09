package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrderResource;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderResourcePO;

/**
 * 20261009-chenweihua
 * FeRsvOrderResource 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderResourceConverter {

    private FeRsvOrderResourceConverter() {
    }

    public static FeRsvOrderResource toDomain(FeRsvOrderResourcePO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrderResource entity = new FeRsvOrderResource();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setResourceId(po.getResourceId());
        entity.setResourceRole(po.getResourceRole());
        entity.setUserId(po.getUserId());
        entity.setRoleDesc(po.getRoleDesc());
        entity.setStatus(po.getStatus());
        return entity;
    }

    public static FeRsvOrderResourcePO toPO(FeRsvOrderResource entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderResourcePO po = new FeRsvOrderResourcePO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setResourceId(entity.getResourceId());
        po.setResourceRole(entity.getResourceRole());
        po.setUserId(entity.getUserId());
        po.setRoleDesc(entity.getRoleDesc());
        po.setStatus(entity.getStatus());
        return po;
    }
}
