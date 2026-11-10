package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.infrastructure.persistence.FeOkrObjectivePO;
import org.flowengine.okr.domain.entity.FeOkrObjective;

/**
 * 20261010-chenweihua
 * FeOkrObjective 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeOkrObjectiveConverter {

    private FeOkrObjectiveConverter() {
    }

    public static FeOkrObjective toDomain(FeOkrObjectivePO po) {
        if (po == null) {
            return null;
        }
        FeOkrObjective entity = new FeOkrObjective();
        entity.setId(po.getId());
        entity.setCycleId(po.getCycleId());
        entity.setParentId(po.getParentId());
        entity.setObjectiveNo(po.getObjectiveNo());
        entity.setTitle(po.getTitle());
        entity.setDescription(po.getDescription());
        entity.setLevel(po.getLevel());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setWeight(po.getWeight());
        entity.setProgress(po.getProgress());
        entity.setStatus(po.getStatus());
        entity.setObjectiveType(po.getObjectiveType());
        entity.setProjectId(po.getProjectId());
        entity.setProjectNo(po.getProjectNo());
        entity.setIsPublic(po.getIsPublic());
        // 20261110-chenweihua：可见性档位（需求 8），漏映射会让所有目标都退化成「未声明」
        entity.setVisibility(po.getVisibility());
        entity.setAttachJson(po.getAttachJson());
        entity.setParticipantJson(po.getParticipantJson());
        entity.setCcJson(po.getCcJson());
        entity.setAbandonReason(po.getAbandonReason());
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

    public static FeOkrObjectivePO toPO(FeOkrObjective entity) {
        if (entity == null) {
            return null;
        }
        FeOkrObjectivePO po = new FeOkrObjectivePO();
        po.setId(entity.getId());
        po.setCycleId(entity.getCycleId());
        po.setParentId(entity.getParentId());
        po.setObjectiveNo(entity.getObjectiveNo());
        po.setTitle(entity.getTitle());
        po.setDescription(entity.getDescription());
        po.setLevel(entity.getLevel());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setWeight(entity.getWeight());
        po.setProgress(entity.getProgress());
        po.setStatus(entity.getStatus());
        po.setObjectiveType(entity.getObjectiveType());
        po.setProjectId(entity.getProjectId());
        po.setProjectNo(entity.getProjectNo());
        po.setIsPublic(entity.getIsPublic());
        po.setVisibility(entity.getVisibility());
        po.setAttachJson(entity.getAttachJson());
        po.setParticipantJson(entity.getParticipantJson());
        po.setCcJson(entity.getCcJson());
        po.setAbandonReason(entity.getAbandonReason());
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
