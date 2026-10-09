package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.infrastructure.persistence.FeRsvTicketPrioRulePO;

/**
 * 20261009-chenweihua
 * FeRsvTicketPrioRule 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvTicketPrioRuleConverter {

    private FeRsvTicketPrioRuleConverter() {
    }

    public static FeRsvTicketPrioRule toDomain(FeRsvTicketPrioRulePO po) {
        if (po == null) {
            return null;
        }
        FeRsvTicketPrioRule entity = new FeRsvTicketPrioRule();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setServiceId(po.getServiceId());
        entity.setFieldCode(po.getFieldCode());
        entity.setOperator(po.getOperator());
        entity.setValue(po.getValue());
        entity.setTargetPrio(po.getTargetPrio());
        entity.setSort(po.getSort());
        entity.setEnabled(po.getEnabled());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvTicketPrioRulePO toPO(FeRsvTicketPrioRule entity) {
        if (entity == null) {
            return null;
        }
        FeRsvTicketPrioRulePO po = new FeRsvTicketPrioRulePO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setServiceId(entity.getServiceId());
        po.setFieldCode(entity.getFieldCode());
        po.setOperator(entity.getOperator());
        po.setValue(entity.getValue());
        po.setTargetPrio(entity.getTargetPrio());
        po.setSort(entity.getSort());
        po.setEnabled(entity.getEnabled());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
