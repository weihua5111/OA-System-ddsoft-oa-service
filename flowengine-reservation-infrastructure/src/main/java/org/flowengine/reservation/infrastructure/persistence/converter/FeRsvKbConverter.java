package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.infrastructure.persistence.FeRsvKbPO;

/**
 * 20261009-chenweihua
 * FeRsvKb 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvKbConverter {

    private FeRsvKbConverter() {
    }

    public static FeRsvKb toDomain(FeRsvKbPO po) {
        if (po == null) {
            return null;
        }
        FeRsvKb entity = new FeRsvKb();
        entity.setId(po.getId());
        entity.setTitle(po.getTitle());
        entity.setFaultCodeId(po.getFaultCodeId());
        entity.setContent(po.getContent());
        entity.setTags(po.getTags());
        entity.setViewCount(po.getViewCount());
        entity.setHelpfulCount(po.getHelpfulCount());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvKbPO toPO(FeRsvKb entity) {
        if (entity == null) {
            return null;
        }
        FeRsvKbPO po = new FeRsvKbPO();
        po.setId(entity.getId());
        po.setTitle(entity.getTitle());
        po.setFaultCodeId(entity.getFaultCodeId());
        po.setContent(entity.getContent());
        po.setTags(entity.getTags());
        po.setViewCount(entity.getViewCount());
        po.setHelpfulCount(entity.getHelpfulCount());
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
