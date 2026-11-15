package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.infrastructure.persistence.FePartnerInvoicePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerInvoice 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerInvoiceConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerInvoiceConverter() {
    }

    public static FePartnerInvoice toDomain(FePartnerInvoicePO po) {
        if (po == null) {
            return null;
        }
        FePartnerInvoice entity = new FePartnerInvoice();
        entity.setId(po.getId());
        entity.setInvoiceNo(po.getInvoiceNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setPoNo(po.getPoNo());
        entity.setReceiptNo(po.getReceiptNo());
        entity.setQty(po.getQty());
        entity.setUnitPrice(po.getUnitPrice());
        entity.setTaxRate(po.getTaxRate());
        entity.setInvoiceDate(po.getInvoiceDate() == null ? null : po.getInvoiceDate().format(DATE));
        entity.setTermDays(po.getTermDays());
        entity.setStatus(po.getStatus());
        entity.setDeductions(po.getDeductions());
        entity.setPaymentSuspended(po.getPaymentSuspended());
        entity.setHandleAction(po.getHandleAction());
        entity.setHandledBy(po.getHandledBy());
        entity.setHandledAt(po.getHandledAt() == null ? null : po.getHandledAt().format(DATE));
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setVersion(po.getVersion());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerInvoicePO toPO(FePartnerInvoice entity) {
        if (entity == null) {
            return null;
        }
        FePartnerInvoicePO po = new FePartnerInvoicePO();
        po.setId(entity.getId());
        po.setInvoiceNo(entity.getInvoiceNo());
        po.setPartnerId(entity.getPartnerId());
        po.setPoNo(entity.getPoNo());
        po.setReceiptNo(entity.getReceiptNo());
        po.setQty(entity.getQty());
        po.setUnitPrice(entity.getUnitPrice());
        po.setTaxRate(entity.getTaxRate());
        po.setInvoiceDate(parseDate(entity.getInvoiceDate(), "开票日期"));
        po.setTermDays(entity.getTermDays());
        po.setStatus(entity.getStatus());
        po.setDeductions(entity.getDeductions());
        po.setPaymentSuspended(entity.getPaymentSuspended());
        po.setHandleAction(entity.getHandleAction());
        po.setHandledBy(entity.getHandledBy());
        po.setHandledAt(parseDate(entity.getHandledAt(), "处理日期"));
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setVersion(entity.getVersion());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}