package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;
import org.flowengine.partner.infrastructure.persistence.FePartnerIdentityRegisterPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerIdentityRegister 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * submittedAt/decidedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库；
 * attachments/fixHistory 为 JSON 数组 text 列，String 原样透传（出参经 JsonTextSerializer）。
 */
public final class FePartnerIdentityRegisterConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerIdentityRegisterConverter() {
    }

    public static FePartnerIdentityRegister toDomain(FePartnerIdentityRegisterPO po) {
        if (po == null) {
            return null;
        }
        FePartnerIdentityRegister entity = new FePartnerIdentityRegister();
        entity.setId(po.getId());
        entity.setRole(po.getRole());
        entity.setPartySnapshot(po.getPartySnapshot());
        entity.setAttachments(po.getAttachments());
        entity.setStatus(po.getStatus());
        entity.setConclusion(po.getConclusion());
        entity.setRejectReason(po.getRejectReason());
        entity.setFixHistory(po.getFixHistory());
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setDecidedAt(formatDate(po.getDecidedAt()));
        entity.setDecidedBy(po.getDecidedBy());
        entity.setAdmissionId(po.getAdmissionId());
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

    public static FePartnerIdentityRegisterPO toPO(FePartnerIdentityRegister entity) {
        if (entity == null) {
            return null;
        }
        FePartnerIdentityRegisterPO po = new FePartnerIdentityRegisterPO();
        po.setId(entity.getId());
        po.setRole(entity.getRole());
        po.setPartySnapshot(entity.getPartySnapshot());
        po.setAttachments(entity.getAttachments());
        po.setStatus(entity.getStatus());
        po.setConclusion(entity.getConclusion());
        po.setRejectReason(entity.getRejectReason());
        po.setFixHistory(entity.getFixHistory());
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "提交日期"));
        po.setDecidedAt(parseDate(entity.getDecidedAt(), "审批日期"));
        po.setDecidedBy(entity.getDecidedBy());
        po.setAdmissionId(entity.getAdmissionId());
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