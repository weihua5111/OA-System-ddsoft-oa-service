package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalOrderPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerPortalOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 各 *_at 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 * price 是「元/件」BigDecimal，直接透传；订单金额（万元）仅前端派生，不落库。
 */
public final class FePartnerPortalOrderConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPortalOrderConverter() {
    }

    public static FePartnerPortalOrder toDomain(FePartnerPortalOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalOrder entity = new FePartnerPortalOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setQty(po.getQty());
        entity.setPrice(po.getPrice());
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(formatDate(po.getCreatedAt()));
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setConfirmedAt(formatDate(po.getConfirmedAt()));
        entity.setShippedAt(formatDate(po.getShippedAt()));
        entity.setReceivedAt(formatDate(po.getReceivedAt()));
        entity.setCancelledAt(formatDate(po.getCancelledAt()));
        entity.setCancelReason(po.getCancelReason());
        entity.setTrackingNo(po.getTrackingNo());
        entity.setInquiryId(po.getInquiryId());
        entity.setNote(po.getNote());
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

    public static FePartnerPortalOrderPO toPO(FePartnerPortalOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalOrderPO po = new FePartnerPortalOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setPartnerId(entity.getPartnerId());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setQty(entity.getQty());
        po.setPrice(entity.getPrice());
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "提交日期"));
        po.setConfirmedAt(parseDate(entity.getConfirmedAt(), "确认日期"));
        po.setShippedAt(parseDate(entity.getShippedAt(), "发货日期"));
        po.setReceivedAt(parseDate(entity.getReceivedAt(), "收货日期"));
        po.setCancelledAt(parseDate(entity.getCancelledAt(), "取消日期"));
        po.setCancelReason(entity.getCancelReason());
        po.setTrackingNo(entity.getTrackingNo());
        po.setInquiryId(entity.getInquiryId());
        po.setNote(entity.getNote());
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