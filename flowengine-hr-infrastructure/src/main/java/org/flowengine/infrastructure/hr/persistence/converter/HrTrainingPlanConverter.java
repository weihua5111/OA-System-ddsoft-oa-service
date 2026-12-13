package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.infrastructure.hr.persistence.HrTrainingPlanPO;

/**
 * HrTrainingPlan 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrTrainingPlanConverter {

    private HrTrainingPlanConverter() {
    }

    public static HrTrainingPlan toDomain(HrTrainingPlanPO po) {
        if (po == null) {
            return null;
        }
        HrTrainingPlan entity = new HrTrainingPlan();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setYear(po.getYear());
        entity.setCourseIds(po.getCourseIds());
        entity.setBudget(po.getBudget());
        entity.setScopeDeptIds(po.getScopeDeptIds());
        entity.setStatus(po.getStatus());
        entity.setProcessInstanceId(po.getProcessInstanceId());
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

    public static HrTrainingPlanPO toPO(HrTrainingPlan entity) {
        if (entity == null) {
            return null;
        }
        HrTrainingPlanPO po = new HrTrainingPlanPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setYear(entity.getYear());
        po.setCourseIds(entity.getCourseIds());
        po.setBudget(entity.getBudget());
        po.setScopeDeptIds(entity.getScopeDeptIds());
        po.setStatus(entity.getStatus());
        po.setProcessInstanceId(entity.getProcessInstanceId());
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
