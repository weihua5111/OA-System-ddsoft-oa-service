package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.infrastructure.persistence.FePartnerAdmissionPO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerAdmission 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd / yyyy-MM-dd HH:mm:ss，实体 String 承接，PO LocalDate/LocalDateTime 落库；
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerAdmissionConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerAdmissionConverter() {
    }

    public static FePartnerAdmission toDomain(FePartnerAdmissionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAdmission entity = new FePartnerAdmission();
        entity.setId(po.getId());
        entity.setAdmissionNo(po.getAdmissionNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setPartnerName(po.getPartnerName());
        entity.setRoleType(po.getRoleType());
        entity.setSource(po.getSource());
        entity.setStatus(po.getStatus());
        entity.setSubmitDate(po.getSubmitDate() == null ? null : po.getSubmitDate().format(DATE));
        entity.setReviewBy(po.getReviewBy());
        entity.setReviewTime(po.getReviewTime() == null ? null : po.getReviewTime().format(DATETIME));
        entity.setReviewOpinion(po.getReviewOpinion());
        entity.setScore(po.getScore());
        entity.setVersion(po.getVersion());
        entity.setFormData(po.getFormData());
        entity.setProcessInstId(po.getProcessInstId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerAdmissionPO toPO(FePartnerAdmission entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAdmissionPO po = new FePartnerAdmissionPO();
        po.setId(entity.getId());
        po.setAdmissionNo(entity.getAdmissionNo());
        po.setPartnerId(entity.getPartnerId());
        po.setPartnerName(entity.getPartnerName());
        po.setRoleType(entity.getRoleType());
        po.setSource(entity.getSource());
        po.setStatus(entity.getStatus());
        po.setSubmitDate(parseDate(entity.getSubmitDate(), "提交日期"));
        po.setReviewBy(entity.getReviewBy());
        po.setReviewTime(parseDateTime(entity.getReviewTime(), "审核时间"));
        po.setReviewOpinion(entity.getReviewOpinion());
        po.setScore(entity.getScore());
        po.setFormData(entity.getFormData());
        po.setProcessInstId(entity.getProcessInstId());
        po.setVersion(entity.getVersion());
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

    private static LocalDateTime parseDateTime(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}