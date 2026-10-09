package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowStepPO;

/**
 * 20261009-chenweihua
 * FeRsvFlowStep 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvFlowStepConverter {

    private FeRsvFlowStepConverter() {
    }

    public static FeRsvFlowStep toDomain(FeRsvFlowStepPO po) {
        if (po == null) {
            return null;
        }
        FeRsvFlowStep entity = new FeRsvFlowStep();
        entity.setId(po.getId());
        entity.setTemplateId(po.getTemplateId());
        entity.setStepNo(po.getStepNo());
        entity.setStepKey(po.getStepKey());
        entity.setEnabled(po.getEnabled());
        entity.setAutoSkip(po.getAutoSkip());
        entity.setExecutorType(po.getExecutorType());
        entity.setTimeoutMinutes(po.getTimeoutMinutes());
        entity.setSort(po.getSort());
        return entity;
    }

    public static FeRsvFlowStepPO toPO(FeRsvFlowStep entity) {
        if (entity == null) {
            return null;
        }
        FeRsvFlowStepPO po = new FeRsvFlowStepPO();
        po.setId(entity.getId());
        po.setTemplateId(entity.getTemplateId());
        po.setStepNo(entity.getStepNo());
        po.setStepKey(entity.getStepKey());
        po.setEnabled(entity.getEnabled());
        po.setAutoSkip(entity.getAutoSkip());
        po.setExecutorType(entity.getExecutorType());
        po.setTimeoutMinutes(entity.getTimeoutMinutes());
        po.setSort(entity.getSort());
        return po;
    }
}
