package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.infrastructure.persistence.FeRsvScenePO;

/**
 * 20261009-chenweihua
 * FeRsvScene 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvSceneConverter {

    private FeRsvSceneConverter() {
    }

    public static FeRsvScene toDomain(FeRsvScenePO po) {
        if (po == null) {
            return null;
        }
        FeRsvScene entity = new FeRsvScene();
        entity.setId(po.getId());
        entity.setParentId(po.getParentId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setIcon(po.getIcon());
        entity.setCover(po.getCover());
        entity.setIntro(po.getIntro());
        entity.setFeatureFlags(po.getFeatureFlags());
        entity.setSort(po.getSort());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvScenePO toPO(FeRsvScene entity) {
        if (entity == null) {
            return null;
        }
        FeRsvScenePO po = new FeRsvScenePO();
        po.setId(entity.getId());
        po.setParentId(entity.getParentId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setIcon(entity.getIcon());
        po.setCover(entity.getCover());
        po.setIntro(entity.getIntro());
        po.setFeatureFlags(entity.getFeatureFlags());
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
