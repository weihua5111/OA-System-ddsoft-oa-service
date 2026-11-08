package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.domain.entity.FeOkrObjectiveCollaborator;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectiveCollaboratorPO;

/**
 * 20261107-chenweihua
 * 目标协作人领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrObjectiveCollaboratorConverter {

    private FeOkrObjectiveCollaboratorConverter() {
    }

    public static FeOkrObjectiveCollaborator toDomain(FeOkrObjectiveCollaboratorPO po) {
        if (po == null) {
            return null;
        }
        FeOkrObjectiveCollaborator entity = new FeOkrObjectiveCollaborator();
        entity.setId(po.getId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setUserId(po.getUserId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrObjectiveCollaboratorPO toPO(FeOkrObjectiveCollaborator entity) {
        if (entity == null) {
            return null;
        }
        FeOkrObjectiveCollaboratorPO po = new FeOkrObjectiveCollaboratorPO();
        po.setId(entity.getId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setUserId(entity.getUserId());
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
