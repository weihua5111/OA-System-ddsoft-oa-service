package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.domain.entity.FeOkrObjectiveReply;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectiveReplyPO;

/**
 * 20261107-chenweihua
 * 目标回复领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * replierName / relatedObjectiveTitle 是仅内存字段，不参与映射。
 */
public final class FeOkrObjectiveReplyConverter {

    private FeOkrObjectiveReplyConverter() {
    }

    public static FeOkrObjectiveReply toDomain(FeOkrObjectiveReplyPO po) {
        if (po == null) {
            return null;
        }
        FeOkrObjectiveReply entity = new FeOkrObjectiveReply();
        entity.setId(po.getId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setContent(po.getContent());
        entity.setAttachJson(po.getAttachJson());
        entity.setCompleteStatus(po.getCompleteStatus());
        entity.setRelatedObjectiveId(po.getRelatedObjectiveId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrObjectiveReplyPO toPO(FeOkrObjectiveReply entity) {
        if (entity == null) {
            return null;
        }
        FeOkrObjectiveReplyPO po = new FeOkrObjectiveReplyPO();
        po.setId(entity.getId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setContent(entity.getContent());
        po.setAttachJson(entity.getAttachJson());
        po.setCompleteStatus(entity.getCompleteStatus());
        po.setRelatedObjectiveId(entity.getRelatedObjectiveId());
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
