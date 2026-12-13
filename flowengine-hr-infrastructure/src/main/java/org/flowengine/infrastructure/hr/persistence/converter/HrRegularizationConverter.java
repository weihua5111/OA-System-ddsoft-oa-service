package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.infrastructure.hr.persistence.HrRegularizationPO;

/**
 * HrRegularization 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrRegularizationConverter {

    private HrRegularizationConverter() {
    }

    public static HrRegularization toDomain(HrRegularizationPO po) {
        if (po == null) {
            return null;
        }
        HrRegularization entity = new HrRegularization();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setRegularDate(po.getRegularDate());
        entity.setNewLevelId(po.getNewLevelId());
        entity.setNewSalary(po.getNewSalary());
        entity.setSummary(po.getSummary());
        entity.setEvaluation(po.getEvaluation());
        entity.setApprovalStatus(po.getApprovalStatus());
        entity.setProcessInstanceId(po.getProcessInstanceId());
        entity.setApprovedBy(po.getApprovedBy());
        entity.setApprovedTime(po.getApprovedTime());
        entity.setApprovalComment(po.getApprovalComment());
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

    public static HrRegularizationPO toPO(HrRegularization entity) {
        if (entity == null) {
            return null;
        }
        HrRegularizationPO po = new HrRegularizationPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setRegularDate(entity.getRegularDate());
        po.setNewLevelId(entity.getNewLevelId());
        po.setNewSalary(entity.getNewSalary());
        po.setSummary(entity.getSummary());
        po.setEvaluation(entity.getEvaluation());
        po.setApprovalStatus(entity.getApprovalStatus());
        po.setProcessInstanceId(entity.getProcessInstanceId());
        po.setApprovedBy(entity.getApprovedBy());
        po.setApprovedTime(entity.getApprovedTime());
        po.setApprovalComment(entity.getApprovalComment());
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
