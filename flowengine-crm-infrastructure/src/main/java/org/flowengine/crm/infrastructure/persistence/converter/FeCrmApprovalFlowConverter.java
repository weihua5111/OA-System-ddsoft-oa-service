package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalFlowPO;

/**
 * FeCrmApprovalFlow 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmApprovalFlowConverter {

    private FeCrmApprovalFlowConverter() {
    }

    public static FeCrmApprovalFlow toDomain(FeCrmApprovalFlowPO po) {
        if (po == null) {
            return null;
        }
        FeCrmApprovalFlow entity = new FeCrmApprovalFlow();
        entity.setId(po.getId());
        entity.setApprovalId(po.getApprovalId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setStepNo(po.getStepNo());
        entity.setStepName(po.getStepName());
        entity.setAction(po.getAction());
        entity.setFromStatus(po.getFromStatus());
        entity.setToStatus(po.getToStatus());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setDeptId(po.getDeptId());
        entity.setRemark(po.getRemark());
        entity.setOperateTime(po.getOperateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmApprovalFlowPO toPO(FeCrmApprovalFlow entity) {
        if (entity == null) {
            return null;
        }
        FeCrmApprovalFlowPO po = new FeCrmApprovalFlowPO();
        po.setId(entity.getId());
        po.setApprovalId(entity.getApprovalId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setStepNo(entity.getStepNo());
        po.setStepName(entity.getStepName());
        po.setAction(entity.getAction());
        po.setFromStatus(entity.getFromStatus());
        po.setToStatus(entity.getToStatus());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setDeptId(entity.getDeptId());
        po.setRemark(entity.getRemark());
        po.setOperateTime(entity.getOperateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
