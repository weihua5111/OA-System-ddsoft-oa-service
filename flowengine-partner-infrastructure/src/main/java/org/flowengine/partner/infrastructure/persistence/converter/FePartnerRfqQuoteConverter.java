package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.infrastructure.persistence.FePartnerRfqQuotePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerRfqQuote 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerRfqQuoteConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerRfqQuoteConverter() {
    }

    public static FePartnerRfqQuote toDomain(FePartnerRfqQuotePO po) {
        if (po == null) {
            return null;
        }
        FePartnerRfqQuote entity = new FePartnerRfqQuote();
        entity.setId(po.getId());
        entity.setRfqId(po.getRfqId());
        entity.setPartnerId(po.getPartnerId());
        entity.setQuotedAt(po.getQuotedAt());
        entity.setLines(po.getLines());
        entity.setTaxRate(po.getTaxRate());
        entity.setLeadDays(po.getLeadDays());
        entity.setPaymentTerm(po.getPaymentTerm());
        entity.setValidUntil(po.getValidUntil() == null ? null : po.getValidUntil().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setScore(po.getScore());
        entity.setNote(po.getNote());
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

    public static FePartnerRfqQuotePO toPO(FePartnerRfqQuote entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRfqQuotePO po = new FePartnerRfqQuotePO();
        po.setId(entity.getId());
        po.setRfqId(entity.getRfqId());
        po.setPartnerId(entity.getPartnerId());
        po.setQuotedAt(entity.getQuotedAt());
        po.setLines(entity.getLines());
        po.setTaxRate(entity.getTaxRate());
        po.setLeadDays(entity.getLeadDays());
        po.setPaymentTerm(entity.getPaymentTerm());
        po.setValidUntil(parseDate(entity.getValidUntil(), "报价有效期"));
        po.setStatus(entity.getStatus());
        po.setScore(entity.getScore());
        po.setNote(entity.getNote());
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