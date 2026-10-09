package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvCheckin;
import org.flowengine.reservation.infrastructure.persistence.FeRsvCheckinPO;

/**
 * 20261009-chenweihua
 * FeRsvCheckin 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvCheckinConverter {

    private FeRsvCheckinConverter() {
    }

    public static FeRsvCheckin toDomain(FeRsvCheckinPO po) {
        if (po == null) {
            return null;
        }
        FeRsvCheckin entity = new FeRsvCheckin();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setCheckinType(po.getCheckinType());
        entity.setCheckinTime(po.getCheckinTime());
        entity.setLocation(po.getLocation());
        entity.setDeviceInfo(po.getDeviceInfo());
        entity.setPhotoOssId(po.getPhotoOssId());
        entity.setOperatorId(po.getOperatorId());
        entity.setResult(po.getResult());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvCheckinPO toPO(FeRsvCheckin entity) {
        if (entity == null) {
            return null;
        }
        FeRsvCheckinPO po = new FeRsvCheckinPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setCheckinType(entity.getCheckinType());
        po.setCheckinTime(entity.getCheckinTime());
        po.setLocation(entity.getLocation());
        po.setDeviceInfo(entity.getDeviceInfo());
        po.setPhotoOssId(entity.getPhotoOssId());
        po.setOperatorId(entity.getOperatorId());
        po.setResult(entity.getResult());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
