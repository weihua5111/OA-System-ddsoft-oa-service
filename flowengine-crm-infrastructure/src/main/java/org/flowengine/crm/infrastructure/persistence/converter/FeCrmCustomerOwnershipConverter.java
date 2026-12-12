package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerOwnershipPO;

/**
 * 10）
 * FeCrmCustomerOwnership 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmCustomerOwnershipConverter {

    private FeCrmCustomerOwnershipConverter() {
    }

    public static FeCrmCustomerOwnership toDomain(FeCrmCustomerOwnershipPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCustomerOwnership entity = new FeCrmCustomerOwnership();
        entity.setId(po.getId());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setCustomerType(po.getCustomerType());
        entity.setCustomerStatus(po.getCustomerStatus());
        entity.setIndustry(po.getIndustry());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setPreviousOwnerId(po.getPreviousOwnerId());
        entity.setPreviousOwnerName(po.getPreviousOwnerName());
        entity.setIsPublic(po.getIsPublic());
        entity.setProtectStart(po.getProtectStart());
        entity.setProtectEnd(po.getProtectEnd());
        entity.setActionType(po.getActionType());
        entity.setReason(po.getReason());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setDeptId(po.getDeptId());
        entity.setOperateTime(po.getOperateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmCustomerOwnershipPO toPO(FeCrmCustomerOwnership entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCustomerOwnershipPO po = new FeCrmCustomerOwnershipPO();
        po.setId(entity.getId());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setCustomerType(entity.getCustomerType());
        po.setCustomerStatus(entity.getCustomerStatus());
        po.setIndustry(entity.getIndustry());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setPreviousOwnerId(entity.getPreviousOwnerId());
        po.setPreviousOwnerName(entity.getPreviousOwnerName());
        po.setIsPublic(entity.getIsPublic());
        po.setProtectStart(entity.getProtectStart());
        po.setProtectEnd(entity.getProtectEnd());
        po.setActionType(entity.getActionType());
        po.setReason(entity.getReason());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setDeptId(entity.getDeptId());
        po.setOperateTime(entity.getOperateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
