package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;

/**
 * FeCrmPayment 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmPaymentConverter {

    private FeCrmPaymentConverter() {
    }

    public static FeCrmPayment toDomain(FeCrmPaymentPO po) {
        if (po == null) {
            return null;
        }
        FeCrmPayment entity = new FeCrmPayment();
        entity.setId(po.getId());
        entity.setPaymentNo(po.getPaymentNo());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setAmount(po.getAmount());
        entity.setPaymentDate(po.getPaymentDate());
        entity.setMethod(po.getMethod());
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
        entity.setPeriod(po.getPeriod());
        entity.setPaymentType(po.getPaymentType());
        entity.setApplyTime(po.getApplyTime());
        entity.setApproveTime(po.getApproveTime());
        entity.setDeptId(po.getDeptId());
        entity.setIsTop(po.getIsTop());
        return entity;
    }

    public static FeCrmPaymentPO toPO(FeCrmPayment entity) {
        if (entity == null) {
            return null;
        }
        FeCrmPaymentPO po = new FeCrmPaymentPO();
        po.setId(entity.getId());
        po.setPaymentNo(entity.getPaymentNo());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setAmount(entity.getAmount());
        po.setPaymentDate(entity.getPaymentDate());
        po.setMethod(entity.getMethod());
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
        po.setPeriod(entity.getPeriod());
        po.setPaymentType(entity.getPaymentType());
        po.setApplyTime(entity.getApplyTime());
        po.setApproveTime(entity.getApproveTime());
        po.setDeptId(entity.getDeptId());
        po.setIsTop(entity.getIsTop());
        return po;
    }
}
