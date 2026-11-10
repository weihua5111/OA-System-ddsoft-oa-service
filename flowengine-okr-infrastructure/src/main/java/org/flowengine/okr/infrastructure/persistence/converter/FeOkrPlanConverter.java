package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.infrastructure.persistence.FeOkrPlanPO;

/**
 * FeOkrPlan 领域实体 ↔ 持久化对象转换器。
 * 开发时间：2026-11-10 作者：chenweihua
 *
 * <p>手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链
 * （与 {@link FeOkrTaskLinkConverter} 同一取向，多一个处理器就多一处编译期顺序问题）。
 */
public final class FeOkrPlanConverter {

    private FeOkrPlanConverter() {
    }

    public static FeOkrPlan toDomain(FeOkrPlanPO po) {
        if (po == null) {
            return null;
        }
        FeOkrPlan entity = new FeOkrPlan();
        entity.setId(po.getId());
        entity.setKrId(po.getKrId());
        entity.setObjectiveId(po.getObjectiveId());
        entity.setCycleId(po.getCycleId());
        entity.setTitle(po.getTitle());
        entity.setDescription(po.getDescription());
        entity.setAttachJson(po.getAttachJson());
        entity.setStartDate(po.getStartDate());
        entity.setEndDate(po.getEndDate());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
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

    public static FeOkrPlanPO toPO(FeOkrPlan entity) {
        if (entity == null) {
            return null;
        }
        FeOkrPlanPO po = new FeOkrPlanPO();
        po.setId(entity.getId());
        po.setKrId(entity.getKrId());
        po.setObjectiveId(entity.getObjectiveId());
        po.setCycleId(entity.getCycleId());
        po.setTitle(entity.getTitle());
        po.setDescription(entity.getDescription());
        po.setAttachJson(entity.getAttachJson());
        po.setStartDate(entity.getStartDate());
        po.setEndDate(entity.getEndDate());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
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
