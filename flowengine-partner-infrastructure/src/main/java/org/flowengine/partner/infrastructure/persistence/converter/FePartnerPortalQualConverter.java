package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalQualPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerPortalQual 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * validTo/submittedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerPortalQualConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPortalQualConverter() {
    }

    public static FePartnerPortalQual toDomain(FePartnerPortalQualPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalQual entity = new FePartnerPortalQual();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setName(po.getName());
        entity.setQualNo(po.getQualNo());
        entity.setValidTo(formatDate(po.getValidTo()));
        entity.setStatus(po.getStatus());
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setFileName(po.getFileName());
        entity.setReviewedBy(po.getReviewedBy());
        entity.setReviewNote(po.getReviewNote());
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

    public static FePartnerPortalQualPO toPO(FePartnerPortalQual entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalQualPO po = new FePartnerPortalQualPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setName(entity.getName());
        po.setQualNo(entity.getQualNo());
        po.setValidTo(parseDate(entity.getValidTo(), "资质有效期"));
        po.setStatus(entity.getStatus());
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "提交日期"));
        po.setFileName(entity.getFileName());
        po.setReviewedBy(entity.getReviewedBy());
        po.setReviewNote(entity.getReviewNote());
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