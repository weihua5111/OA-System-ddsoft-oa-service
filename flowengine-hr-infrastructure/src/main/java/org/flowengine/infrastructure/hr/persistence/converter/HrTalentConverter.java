package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.infrastructure.hr.persistence.HrTalentPO;

/**
 * HrTalent 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrTalentConverter {

    private HrTalentConverter() {
    }

    public static HrTalent toDomain(HrTalentPO po) {
        if (po == null) {
            return null;
        }
        HrTalent entity = new HrTalent();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setSource(po.getSource());
        entity.setUserId(po.getUserId());
        entity.setTags(po.getTags());
        entity.setPerformance(po.getPerformance());
        entity.setPotential(po.getPotential());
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

    public static HrTalentPO toPO(HrTalent entity) {
        if (entity == null) {
            return null;
        }
        HrTalentPO po = new HrTalentPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setSource(entity.getSource());
        po.setUserId(entity.getUserId());
        po.setTags(entity.getTags());
        po.setPerformance(entity.getPerformance());
        po.setPotential(entity.getPotential());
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
