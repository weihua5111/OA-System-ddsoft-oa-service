package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAreaPO;

/**
 * 20261009-chenweihua
 * FeRsvServiceArea 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceAreaConverter {

    private FeRsvServiceAreaConverter() {
    }

    public static FeRsvServiceArea toDomain(FeRsvServiceAreaPO po) {
        if (po == null) {
            return null;
        }
        FeRsvServiceArea entity = new FeRsvServiceArea();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setAreaType(po.getAreaType());
        entity.setCenterLng(po.getCenterLng());
        entity.setCenterLat(po.getCenterLat());
        entity.setRadiusKm(po.getRadiusKm());
        entity.setDistrictCodes(po.getDistrictCodes());
        entity.setPolygonGeojson(po.getPolygonGeojson());
        entity.setRemark(po.getRemark());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServiceAreaPO toPO(FeRsvServiceArea entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServiceAreaPO po = new FeRsvServiceAreaPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setAreaType(entity.getAreaType());
        po.setCenterLng(entity.getCenterLng());
        po.setCenterLat(entity.getCenterLat());
        po.setRadiusKm(entity.getRadiusKm());
        po.setDistrictCodes(entity.getDistrictCodes());
        po.setPolygonGeojson(entity.getPolygonGeojson());
        po.setRemark(entity.getRemark());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
