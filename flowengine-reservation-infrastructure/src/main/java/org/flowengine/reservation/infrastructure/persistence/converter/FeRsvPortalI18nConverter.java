package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvPortalI18n;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalI18nPO;

/**
 * 20261009-chenweihua
 * FeRsvPortalI18n 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvPortalI18nConverter {

    private FeRsvPortalI18nConverter() {
    }

    public static FeRsvPortalI18n toDomain(FeRsvPortalI18nPO po) {
        if (po == null) {
            return null;
        }
        FeRsvPortalI18n entity = new FeRsvPortalI18n();
        entity.setId(po.getId());
        entity.setPortalId(po.getPortalId());
        entity.setLang(po.getLang());
        entity.setLabelGroup(po.getLabelGroup());
        entity.setLabelKey(po.getLabelKey());
        entity.setLabelValue(po.getLabelValue());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvPortalI18nPO toPO(FeRsvPortalI18n entity) {
        if (entity == null) {
            return null;
        }
        FeRsvPortalI18nPO po = new FeRsvPortalI18nPO();
        po.setId(entity.getId());
        po.setPortalId(entity.getPortalId());
        po.setLang(entity.getLang());
        po.setLabelGroup(entity.getLabelGroup());
        po.setLabelKey(entity.getLabelKey());
        po.setLabelValue(entity.getLabelValue());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
