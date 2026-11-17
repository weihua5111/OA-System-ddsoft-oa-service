package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalEnrollmentPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerPortalEnrollment 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * enrolledAt/completedAt/certValidTo 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerPortalEnrollmentConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPortalEnrollmentConverter() {
    }

    public static FePartnerPortalEnrollment toDomain(FePartnerPortalEnrollmentPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalEnrollment entity = new FePartnerPortalEnrollment();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setCourseId(po.getCourseId());
        entity.setStatus(po.getStatus());
        entity.setProgress(po.getProgress());
        entity.setEnrolledAt(formatDate(po.getEnrolledAt()));
        entity.setCompletedAt(formatDate(po.getCompletedAt()));
        entity.setCertNo(po.getCertNo());
        entity.setCertValidTo(formatDate(po.getCertValidTo()));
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

    public static FePartnerPortalEnrollmentPO toPO(FePartnerPortalEnrollment entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalEnrollmentPO po = new FePartnerPortalEnrollmentPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setCourseId(entity.getCourseId());
        po.setStatus(entity.getStatus());
        po.setProgress(entity.getProgress());
        po.setEnrolledAt(parseDate(entity.getEnrolledAt(), "报名日期"));
        po.setCompletedAt(parseDate(entity.getCompletedAt(), "结业日期"));
        po.setCertNo(entity.getCertNo());
        po.setCertValidTo(parseDate(entity.getCertValidTo(), "证书有效期"));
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
