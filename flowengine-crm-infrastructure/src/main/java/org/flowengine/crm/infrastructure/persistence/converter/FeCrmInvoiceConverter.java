package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.infrastructure.persistence.FeCrmInvoicePO;

/**
 * 20261026-chenweihua
 * FeCrmInvoice 领域实体 ↔ 持久化对象转换器（映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmInvoiceConverter {

    private FeCrmInvoiceConverter() {
    }

    public static FeCrmInvoice toDomain(FeCrmInvoicePO po) {
        if (po == null) {
            return null;
        }
        FeCrmInvoice entity = new FeCrmInvoice();
        entity.setId(po.getId());
        entity.setInvoiceNo(po.getInvoiceNo());
        entity.setInvoiceCode(po.getInvoiceCode());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setAmount(po.getAmount());
        entity.setTaxAmount(po.getTaxAmount());
        entity.setInvoiceType(po.getInvoiceType());
        entity.setInvoiceDate(po.getInvoiceDate());
        entity.setStatus(po.getStatus());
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
        entity.setRemarkInfo(po.getRemarkInfo());
        entity.setOrderOwnerId(po.getOrderOwnerId());
        entity.setDeptId(po.getDeptId());
        return entity;
    }

    public static FeCrmInvoicePO toPO(FeCrmInvoice entity) {
        if (entity == null) {
            return null;
        }
        FeCrmInvoicePO po = new FeCrmInvoicePO();
        po.setId(entity.getId());
        po.setInvoiceNo(entity.getInvoiceNo());
        po.setInvoiceCode(entity.getInvoiceCode());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setAmount(entity.getAmount());
        po.setTaxAmount(entity.getTaxAmount());
        po.setInvoiceType(entity.getInvoiceType());
        po.setInvoiceDate(entity.getInvoiceDate());
        po.setStatus(entity.getStatus());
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
        po.setRemarkInfo(entity.getRemarkInfo());
        po.setOrderOwnerId(entity.getOrderOwnerId());
        po.setDeptId(entity.getDeptId());
        return po;
    }
}
