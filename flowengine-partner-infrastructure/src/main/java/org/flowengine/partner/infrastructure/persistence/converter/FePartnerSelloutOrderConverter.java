package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerSelloutOrderPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerSelloutOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerSelloutOrderConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerSelloutOrderConverter() {
    }

    public static FePartnerSelloutOrder toDomain(FePartnerSelloutOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSelloutOrder entity = new FePartnerSelloutOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setStoreId(po.getStoreId());
        entity.setSku(po.getSku());
        entity.setLine(po.getLine());
        entity.setQty(po.getQty());
        entity.setAmount(po.getAmount());
        entity.setOrderDate(po.getOrderDate() == null ? null : po.getOrderDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setReturnReason(po.getReturnReason());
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

    public static FePartnerSelloutOrderPO toPO(FePartnerSelloutOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSelloutOrderPO po = new FePartnerSelloutOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setPartnerId(entity.getPartnerId());
        po.setStoreId(entity.getStoreId());
        po.setSku(entity.getSku());
        po.setLine(entity.getLine());
        po.setQty(entity.getQty());
        po.setAmount(entity.getAmount());
        po.setOrderDate(parseDate(entity.getOrderDate(), "报单日期"));
        po.setStatus(entity.getStatus());
        po.setReturnReason(entity.getReturnReason());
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