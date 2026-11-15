package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerPurchaseOrderPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPurchaseOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerPurchaseOrderConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPurchaseOrderConverter() {
    }

    public static FePartnerPurchaseOrder toDomain(FePartnerPurchaseOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPurchaseOrder entity = new FePartnerPurchaseOrder();
        entity.setId(po.getId());
        entity.setPoNo(po.getPoNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setRfqId(po.getRfqId());
        entity.setItems(po.getItems());
        entity.setStatus(po.getStatus());
        entity.setOrderDate(po.getOrderDate() == null ? null : po.getOrderDate().format(DATE));
        entity.setPromisedDate(po.getPromisedDate() == null ? null : po.getPromisedDate().format(DATE));
        entity.setReceivedDate(po.getReceivedDate() == null ? null : po.getReceivedDate().format(DATE));
        entity.setBuyer(po.getBuyer());
        entity.setTotalAmount(po.getTotalAmount());
        entity.setDeliveryAddress(po.getDeliveryAddress());
        entity.setChangeCount(po.getChangeCount());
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

    public static FePartnerPurchaseOrderPO toPO(FePartnerPurchaseOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPurchaseOrderPO po = new FePartnerPurchaseOrderPO();
        po.setId(entity.getId());
        po.setPoNo(entity.getPoNo());
        po.setPartnerId(entity.getPartnerId());
        po.setRfqId(entity.getRfqId());
        po.setItems(entity.getItems());
        po.setStatus(entity.getStatus());
        po.setOrderDate(parseDate(entity.getOrderDate(), "下单日期"));
        po.setPromisedDate(parseDate(entity.getPromisedDate(), "承诺交期"));
        po.setReceivedDate(parseDate(entity.getReceivedDate(), "实际收货日期"));
        po.setBuyer(entity.getBuyer());
        po.setTotalAmount(entity.getTotalAmount());
        po.setDeliveryAddress(entity.getDeliveryAddress());
        po.setChangeCount(entity.getChangeCount());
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
