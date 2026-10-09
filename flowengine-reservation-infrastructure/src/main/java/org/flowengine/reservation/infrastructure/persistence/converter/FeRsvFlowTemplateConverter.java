package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowTemplatePO;

/**
 * 20261009-chenweihua
 * FeRsvFlowTemplate 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvFlowTemplateConverter {

    private FeRsvFlowTemplateConverter() {
    }

    public static FeRsvFlowTemplate toDomain(FeRsvFlowTemplatePO po) {
        if (po == null) {
            return null;
        }
        FeRsvFlowTemplate entity = new FeRsvFlowTemplate();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setCode(po.getCode());
        entity.setVersion(po.getVersion());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvFlowTemplatePO toPO(FeRsvFlowTemplate entity) {
        if (entity == null) {
            return null;
        }
        FeRsvFlowTemplatePO po = new FeRsvFlowTemplatePO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setCode(entity.getCode());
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
