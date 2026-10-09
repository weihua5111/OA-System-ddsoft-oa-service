package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvBiPanel;
import org.flowengine.reservation.infrastructure.persistence.FeRsvBiPanelPO;

/**
 * 20261009-chenweihua
 * FeRsvBiPanel 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvBiPanelConverter {

    private FeRsvBiPanelConverter() {
    }

    public static FeRsvBiPanel toDomain(FeRsvBiPanelPO po) {
        if (po == null) {
            return null;
        }
        FeRsvBiPanel entity = new FeRsvBiPanel();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setCode(po.getCode());
        entity.setLayout(po.getLayout());
        entity.setRefreshSeconds(po.getRefreshSeconds());
        entity.setScope(po.getScope());
        entity.setTheme(po.getTheme());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvBiPanelPO toPO(FeRsvBiPanel entity) {
        if (entity == null) {
            return null;
        }
        FeRsvBiPanelPO po = new FeRsvBiPanelPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setCode(entity.getCode());
        po.setLayout(entity.getLayout());
        po.setRefreshSeconds(entity.getRefreshSeconds());
        po.setScope(entity.getScope());
        po.setTheme(entity.getTheme());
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
