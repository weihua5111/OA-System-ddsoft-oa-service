package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.infrastructure.persistence.FeCrmFollowupPO;

/**
 * 20261026-chenweihua
 * FeCrmFollowup 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmFollowupConverter {

    private FeCrmFollowupConverter() {
    }

    public static FeCrmFollowup toDomain(FeCrmFollowupPO po) {
        if (po == null) {
            return null;
        }
        FeCrmFollowup entity = new FeCrmFollowup();
        entity.setId(po.getId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        entity.setFollowType(po.getFollowType());
        entity.setContent(po.getContent());
        entity.setFollowTime(po.getFollowTime());
        entity.setNextFollowupTime(po.getNextFollowupTime());
        entity.setNextContent(po.getNextContent());
        entity.setAttachments(po.getAttachments());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setDeptId(po.getDeptId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmFollowupPO toPO(FeCrmFollowup entity) {
        if (entity == null) {
            return null;
        }
        FeCrmFollowupPO po = new FeCrmFollowupPO();
        po.setId(entity.getId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        po.setFollowType(entity.getFollowType());
        po.setContent(entity.getContent());
        po.setFollowTime(entity.getFollowTime());
        po.setNextFollowupTime(entity.getNextFollowupTime());
        po.setNextContent(entity.getNextContent());
        po.setAttachments(entity.getAttachments());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setDeptId(entity.getDeptId());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
