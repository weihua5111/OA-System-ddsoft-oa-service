package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrReminderRule;
import org.flowengine.infrastructure.hr.persistence.HrReminderRulePO;

/**
 * HrReminderRule 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrReminderRuleConverter {

    private HrReminderRuleConverter() {
    }

    public static HrReminderRule toDomain(HrReminderRulePO po) {
        if (po == null) {
            return null;
        }
        HrReminderRule entity = new HrReminderRule();
        entity.setId(po.getId());
        entity.setKind(po.getKind());
        entity.setAheadDays(po.getAheadDays());
        entity.setEnabled(po.getEnabled());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static HrReminderRulePO toPO(HrReminderRule entity) {
        if (entity == null) {
            return null;
        }
        HrReminderRulePO po = new HrReminderRulePO();
        po.setId(entity.getId());
        po.setKind(entity.getKind());
        po.setAheadDays(entity.getAheadDays());
        po.setEnabled(entity.getEnabled());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
