package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvBiMetric;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiMetricPO;

/**
 * 20261009-chenweihua
 * FeRsvBiMetric 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvBiMetricConverter {

    private FeRsvBiMetricConverter() {
    }

    public static FeRsvBiMetric toDomain(FeRsvBiMetricPO po) {
        if (po == null) {
            return null;
        }
        FeRsvBiMetric entity = new FeRsvBiMetric();
        entity.setId(po.getId());
        entity.setPanelId(po.getPanelId());
        entity.setMetricKey(po.getMetricKey());
        entity.setMetricType(po.getMetricType());
        entity.setTitle(po.getTitle());
        entity.setParams(po.getParams());
        entity.setSort(po.getSort());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvBiMetricPO toPO(FeRsvBiMetric entity) {
        if (entity == null) {
            return null;
        }
        FeRsvBiMetricPO po = new FeRsvBiMetricPO();
        po.setId(entity.getId());
        po.setPanelId(entity.getPanelId());
        po.setMetricKey(entity.getMetricKey());
        po.setMetricType(entity.getMetricType());
        po.setTitle(entity.getTitle());
        po.setParams(entity.getParams());
        po.setSort(entity.getSort());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
