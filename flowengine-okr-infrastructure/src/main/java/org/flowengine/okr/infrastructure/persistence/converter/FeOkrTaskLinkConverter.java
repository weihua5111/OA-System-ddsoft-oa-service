package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrTaskLinkPO;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;

/**
 * 20261010-chenweihua
 * FeOkrTaskLink 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrTaskLinkConverter {

    private FeOkrTaskLinkConverter() {
    }

    public static FeOkrTaskLink toDomain(FeOkrTaskLinkPO po) {
        if (po == null) {
            return null;
        }
        FeOkrTaskLink entity = new FeOkrTaskLink();
        entity.setId(po.getId());
        entity.setKeyResultId(po.getKeyResultId());
        entity.setPlanId(po.getPlanId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setTaskId(po.getTaskId());
        entity.setLinkType(po.getLinkType());
        entity.setMilestoneFlag(po.getMilestoneFlag());
        entity.setSortOrder(po.getSortOrder());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrTaskLinkPO toPO(FeOkrTaskLink entity) {
        if (entity == null) {
            return null;
        }
        FeOkrTaskLinkPO po = new FeOkrTaskLinkPO();
        po.setId(entity.getId());
        po.setKeyResultId(entity.getKeyResultId());
        po.setPlanId(entity.getPlanId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setTaskId(entity.getTaskId());
        po.setLinkType(entity.getLinkType());
        po.setMilestoneFlag(entity.getMilestoneFlag());
        po.setSortOrder(entity.getSortOrder());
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
