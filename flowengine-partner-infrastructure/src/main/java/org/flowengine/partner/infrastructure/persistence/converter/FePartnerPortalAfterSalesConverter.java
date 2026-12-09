package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalAfterSalesPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPortalAfterSales 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * created_at / handled_at 契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库。
 * amount 是「元」BigDecimal，直接透传（前端演示层按万元展示时自行 / 10000）。
 */
public final class FePartnerPortalAfterSalesConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPortalAfterSalesConverter() {
    }

    public static FePartnerPortalAfterSales toDomain(FePartnerPortalAfterSalesPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalAfterSales entity = new FePartnerPortalAfterSales();
        entity.setId(po.getId());
        entity.setAsNo(po.getAsNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setOrderId(po.getOrderId());
        entity.setOrderNo(po.getOrderNo());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setType(po.getType());
        entity.setQty(po.getQty());
        entity.setAmount(po.getAmount());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(formatDate(po.getCreatedAt()));
        entity.setHandledAt(formatDate(po.getHandledAt()));
        entity.setReply(po.getReply());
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

    public static FePartnerPortalAfterSalesPO toPO(FePartnerPortalAfterSales entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalAfterSalesPO po = new FePartnerPortalAfterSalesPO();
        po.setId(entity.getId());
        po.setAsNo(entity.getAsNo());
        po.setPartnerId(entity.getPartnerId());
        po.setOrderId(entity.getOrderId());
        po.setOrderNo(entity.getOrderNo());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setType(entity.getType());
        po.setQty(entity.getQty());
        po.setAmount(entity.getAmount());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "申请日期"));
        po.setHandledAt(parseDate(entity.getHandledAt(), "处理日期"));
        po.setReply(entity.getReply());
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

    private static String formatDate(LocalDate value) {
        return value == null ? null : value.format(DATE);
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
