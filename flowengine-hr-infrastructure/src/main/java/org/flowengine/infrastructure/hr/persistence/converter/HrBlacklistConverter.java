package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.infrastructure.hr.persistence.HrBlacklistPO;

/**
 * HrBlacklist 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrBlacklistConverter {

    private HrBlacklistConverter() {
    }

    public static HrBlacklist toDomain(HrBlacklistPO po) {
        if (po == null) {
            return null;
        }
        HrBlacklist entity = new HrBlacklist();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setPhone(po.getPhone());
        entity.setReason(po.getReason());
        entity.setAttachments(po.getAttachments());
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

    public static HrBlacklistPO toPO(HrBlacklist entity) {
        if (entity == null) {
            return null;
        }
        HrBlacklistPO po = new HrBlacklistPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setPhone(entity.getPhone());
        po.setReason(entity.getReason());
        po.setAttachments(entity.getAttachments());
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
