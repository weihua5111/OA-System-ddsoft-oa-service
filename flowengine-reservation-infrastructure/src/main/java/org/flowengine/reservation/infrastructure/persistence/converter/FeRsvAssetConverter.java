package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvAsset;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAssetPO;

/**
 * 20261009-chenweihua
 * FeRsvAsset 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvAssetConverter {

    private FeRsvAssetConverter() {
    }

    public static FeRsvAsset toDomain(FeRsvAssetPO po) {
        if (po == null) {
            return null;
        }
        FeRsvAsset entity = new FeRsvAsset();
        entity.setId(po.getId());
        entity.setAssetNo(po.getAssetNo());
        entity.setAssetName(po.getAssetName());
        entity.setCategoryPath(po.getCategoryPath());
        entity.setModel(po.getModel());
        entity.setBrand(po.getBrand());
        entity.setLocation(po.getLocation());
        entity.setDeptId(po.getDeptId());
        entity.setOwnerUserId(po.getOwnerUserId());
        entity.setWarrantyEnd(po.getWarrantyEnd());
        entity.setMaintCycle(po.getMaintCycle());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvAssetPO toPO(FeRsvAsset entity) {
        if (entity == null) {
            return null;
        }
        FeRsvAssetPO po = new FeRsvAssetPO();
        po.setId(entity.getId());
        po.setAssetNo(entity.getAssetNo());
        po.setAssetName(entity.getAssetName());
        po.setCategoryPath(entity.getCategoryPath());
        po.setModel(entity.getModel());
        po.setBrand(entity.getBrand());
        po.setLocation(entity.getLocation());
        po.setDeptId(entity.getDeptId());
        po.setOwnerUserId(entity.getOwnerUserId());
        po.setWarrantyEnd(entity.getWarrantyEnd());
        po.setMaintCycle(entity.getMaintCycle());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
