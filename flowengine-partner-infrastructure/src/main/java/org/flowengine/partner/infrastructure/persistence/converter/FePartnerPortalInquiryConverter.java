package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalInquiryPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerPortalInquiry 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * createdAt/quotedAt/quoteValidTo 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 * targetPrice/quotedPrice 是「元/件」BigDecimal，直接透传。
 */
public final class FePartnerPortalInquiryConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPortalInquiryConverter() {
    }

    public static FePartnerPortalInquiry toDomain(FePartnerPortalInquiryPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalInquiry entity = new FePartnerPortalInquiry();
        entity.setId(po.getId());
        entity.setInqNo(po.getInqNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setQty(po.getQty());
        entity.setTargetPrice(po.getTargetPrice());
        entity.setNote(po.getNote());
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(formatDate(po.getCreatedAt()));
        entity.setQuotedPrice(po.getQuotedPrice());
        entity.setQuotedAt(formatDate(po.getQuotedAt()));
        entity.setQuoteValidTo(formatDate(po.getQuoteValidTo()));
        entity.setQuoteNote(po.getQuoteNote());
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

    public static FePartnerPortalInquiryPO toPO(FePartnerPortalInquiry entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalInquiryPO po = new FePartnerPortalInquiryPO();
        po.setId(entity.getId());
        po.setInqNo(entity.getInqNo());
        po.setPartnerId(entity.getPartnerId());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setQty(entity.getQty());
        po.setTargetPrice(entity.getTargetPrice());
        po.setNote(entity.getNote());
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "询价日期"));
        po.setQuotedPrice(entity.getQuotedPrice());
        po.setQuotedAt(parseDate(entity.getQuotedAt(), "报价日期"));
        po.setQuoteValidTo(parseDate(entity.getQuoteValidTo(), "报价有效期"));
        po.setQuoteNote(entity.getQuoteNote());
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