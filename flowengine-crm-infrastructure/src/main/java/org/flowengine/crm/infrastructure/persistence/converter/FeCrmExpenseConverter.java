package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.infrastructure.persistence.FeCrmExpensePO;

/**
 * 20261026-chenweihua
 * FeCrmExpense 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmExpenseConverter {

    private FeCrmExpenseConverter() {
    }

    public static FeCrmExpense toDomain(FeCrmExpensePO po) {
        if (po == null) {
            return null;
        }
        FeCrmExpense entity = new FeCrmExpense();
        entity.setId(po.getId());
        entity.setExpenseNo(po.getExpenseNo());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOpportunityId(po.getOpportunityId());
        entity.setOpportunityName(po.getOpportunityName());
        entity.setOrderId(po.getOrderId());
        entity.setExpenseType(po.getExpenseType());
        entity.setAmount(po.getAmount());
        entity.setExpenseDate(po.getExpenseDate());
        entity.setStatus(po.getStatus());
        entity.setReimbursementId(po.getReimbursementId());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setExpenseName(po.getExpenseName());
        entity.setDescription(po.getDescription());
        entity.setDeptId(po.getDeptId());
        return entity;
    }

    public static FeCrmExpensePO toPO(FeCrmExpense entity) {
        if (entity == null) {
            return null;
        }
        FeCrmExpensePO po = new FeCrmExpensePO();
        po.setId(entity.getId());
        po.setExpenseNo(entity.getExpenseNo());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOpportunityId(entity.getOpportunityId());
        po.setOpportunityName(entity.getOpportunityName());
        po.setOrderId(entity.getOrderId());
        po.setExpenseType(entity.getExpenseType());
        po.setAmount(entity.getAmount());
        po.setExpenseDate(entity.getExpenseDate());
        po.setStatus(entity.getStatus());
        po.setReimbursementId(entity.getReimbursementId());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setExpenseName(entity.getExpenseName());
        po.setDescription(entity.getDescription());
        po.setDeptId(entity.getDeptId());
        return po;
    }
}
