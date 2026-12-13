package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.infrastructure.hr.persistence.HrReminderPO;

/**
 * HrReminder 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrReminderConverter {

    private HrReminderConverter() {
    }

    public static HrReminder toDomain(HrReminderPO po) {
        if (po == null) {
            return null;
        }
        HrReminder entity = new HrReminder();
        entity.setId(po.getId());
        entity.setKind(po.getKind());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setDueDate(po.getDueDate());
        entity.setContent(po.getContent());
        entity.setHandled(po.getHandled());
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

    public static HrReminderPO toPO(HrReminder entity) {
        if (entity == null) {
            return null;
        }
        HrReminderPO po = new HrReminderPO();
        po.setId(entity.getId());
        po.setKind(entity.getKind());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setDueDate(entity.getDueDate());
        po.setContent(entity.getContent());
        po.setHandled(entity.getHandled());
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
