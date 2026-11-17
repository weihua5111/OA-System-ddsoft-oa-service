package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.infrastructure.persistence.FePartnerExamRecordPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerExamRecord 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * examAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerExamRecordConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerExamRecordConverter() {
    }

    public static FePartnerExamRecord toDomain(FePartnerExamRecordPO po) {
        if (po == null) {
            return null;
        }
        FePartnerExamRecord entity = new FePartnerExamRecord();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setCourseId(po.getCourseId());
        entity.setEnrollmentId(po.getEnrollmentId());
        entity.setScore(po.getScore());
        entity.setAttempt(po.getAttempt());
        entity.setExamAt(formatDate(po.getExamAt()));
        entity.setExaminer(po.getExaminer());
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

    public static FePartnerExamRecordPO toPO(FePartnerExamRecord entity) {
        if (entity == null) {
            return null;
        }
        FePartnerExamRecordPO po = new FePartnerExamRecordPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setCourseId(entity.getCourseId());
        po.setEnrollmentId(entity.getEnrollmentId());
        po.setScore(entity.getScore());
        po.setAttempt(entity.getAttempt());
        po.setExamAt(parseDate(entity.getExamAt(), "考试日期"));
        po.setExaminer(entity.getExaminer());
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