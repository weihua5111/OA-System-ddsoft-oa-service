package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFormDefPO;

/**
 * 20261009-chenweihua
 * FeRsvFormDef 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvFormDefConverter {

    private FeRsvFormDefConverter() {
    }

    public static FeRsvFormDef toDomain(FeRsvFormDefPO po) {
        if (po == null) {
            return null;
        }
        FeRsvFormDef entity = new FeRsvFormDef();
        entity.setId(po.getId());
        entity.setServiceId(po.getServiceId());
        entity.setFormType(po.getFormType());
        entity.setFormName(po.getFormName());
        entity.setFormContent(po.getFormContent());
        entity.setFormOption(po.getFormOption());
        entity.setVersion(po.getVersion());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvFormDefPO toPO(FeRsvFormDef entity) {
        if (entity == null) {
            return null;
        }
        FeRsvFormDefPO po = new FeRsvFormDefPO();
        po.setId(entity.getId());
        po.setServiceId(entity.getServiceId());
        po.setFormType(entity.getFormType());
        po.setFormName(entity.getFormName());
        po.setFormContent(entity.getFormContent());
        po.setFormOption(entity.getFormOption());
        po.setVersion(entity.getVersion());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
