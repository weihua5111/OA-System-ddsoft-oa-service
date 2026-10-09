package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourceTagPO;

/**
 * 20261009-chenweihua
 * FeRsvResourceTag 领域实体 ↔ 持久化对象转换器。
 * 规范 §5.3：领域实体保持纯 POJO，表映射与转换落在 infrastructure 侧。
 * 手写转换（而非 MapStruct）—— 本模块注解处理器只挂了 lombok，不引额外处理器链。
 */
public final class FeRsvResourceTagConverter {

    private FeRsvResourceTagConverter() {
    }

    public static FeRsvResourceTag toDomain(FeRsvResourceTagPO po) {
        if (po == null) {
            return null;
        }
        FeRsvResourceTag entity = new FeRsvResourceTag();
        entity.setId(po.getId());
        entity.setResourceId(po.getResourceId());
        entity.setTagType(po.getTagType());
        entity.setTagValue(po.getTagValue());
        return entity;
    }

    public static FeRsvResourceTagPO toPO(FeRsvResourceTag entity) {
        if (entity == null) {
            return null;
        }
        FeRsvResourceTagPO po = new FeRsvResourceTagPO();
        po.setId(entity.getId());
        po.setResourceId(entity.getResourceId());
        po.setTagType(entity.getTagType());
        po.setTagValue(entity.getTagValue());
        return po;
    }
}
