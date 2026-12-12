package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.infrastructure.hr.persistence.HrTalentFollowPO;

/**
 * HrTalentFollow 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrTalentFollowConverter {

    private HrTalentFollowConverter() {
    }

    public static HrTalentFollow toDomain(HrTalentFollowPO po) {
        if (po == null) {
            return null;
        }
        HrTalentFollow entity = new HrTalentFollow();
        entity.setId(po.getId());
        entity.setTalentId(po.getTalentId());
        entity.setFollowTime(po.getFollowTime());
        entity.setContent(po.getContent());
        entity.setFollowBy(po.getFollowBy());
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

    public static HrTalentFollowPO toPO(HrTalentFollow entity) {
        if (entity == null) {
            return null;
        }
        HrTalentFollowPO po = new HrTalentFollowPO();
        po.setId(entity.getId());
        po.setTalentId(entity.getTalentId());
        po.setFollowTime(entity.getFollowTime());
        po.setContent(entity.getContent());
        po.setFollowBy(entity.getFollowBy());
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
