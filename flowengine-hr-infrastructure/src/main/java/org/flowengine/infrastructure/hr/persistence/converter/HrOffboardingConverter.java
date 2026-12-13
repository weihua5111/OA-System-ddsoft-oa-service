package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.infrastructure.hr.persistence.HrOffboardingPO;

/**
 * HrOffboarding 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrOffboardingConverter {

    private HrOffboardingConverter() {
    }

    public static HrOffboarding toDomain(HrOffboardingPO po) {
        if (po == null) {
            return null;
        }
        HrOffboarding entity = new HrOffboarding();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setType(po.getType());
        entity.setLastWorkDate(po.getLastWorkDate());
        entity.setReason(po.getReason());
        entity.setHandover(po.getHandover());
        entity.setSettlementDays(po.getSettlementDays());
        entity.setAttachments(po.getAttachments());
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

    public static HrOffboardingPO toPO(HrOffboarding entity) {
        if (entity == null) {
            return null;
        }
        HrOffboardingPO po = new HrOffboardingPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setType(entity.getType());
        po.setLastWorkDate(entity.getLastWorkDate());
        po.setReason(entity.getReason());
        po.setHandover(entity.getHandover());
        po.setSettlementDays(entity.getSettlementDays());
        po.setAttachments(entity.getAttachments());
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
