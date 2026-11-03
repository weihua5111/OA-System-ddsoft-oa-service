package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.infrastructure.persistence.FeCrmRefundPO;

/**
 * 20261026-chenweihua
 * FeCrmRefund 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmRefundConverter {

    private FeCrmRefundConverter() {
    }

    public static FeCrmRefund toDomain(FeCrmRefundPO po) {
        if (po == null) {
            return null;
        }
        FeCrmRefund entity = new FeCrmRefund();
        entity.setId(po.getId());
        entity.setRefundNo(po.getRefundNo());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setAmount(po.getAmount());
        entity.setRefundDate(po.getRefundDate());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setApprovalId(po.getApprovalId());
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
        entity.setMethod(po.getMethod());
        entity.setContactName(po.getContactName());
        entity.setDescription(po.getDescription());
        entity.setApplyTime(po.getApplyTime());
        entity.setDeptId(po.getDeptId());
        return entity;
    }

    public static FeCrmRefundPO toPO(FeCrmRefund entity) {
        if (entity == null) {
            return null;
        }
        FeCrmRefundPO po = new FeCrmRefundPO();
        po.setId(entity.getId());
        po.setRefundNo(entity.getRefundNo());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setAmount(entity.getAmount());
        po.setRefundDate(entity.getRefundDate());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setApprovalId(entity.getApprovalId());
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
        po.setMethod(entity.getMethod());
        po.setContactName(entity.getContactName());
        po.setDescription(entity.getDescription());
        po.setApplyTime(entity.getApplyTime());
        po.setDeptId(entity.getDeptId());
        return po;
    }
}
