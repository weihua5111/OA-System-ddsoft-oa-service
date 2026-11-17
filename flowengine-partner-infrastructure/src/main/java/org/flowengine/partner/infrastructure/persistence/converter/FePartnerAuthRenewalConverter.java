package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuthRenewalPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerAuthRenewal 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerAuthRenewalConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerAuthRenewalConverter() {
    }

    public static FePartnerAuthRenewal toDomain(FePartnerAuthRenewalPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAuthRenewal entity = new FePartnerAuthRenewal();
        entity.setId(po.getId());
        entity.setAuthId(po.getAuthId());
        entity.setOldValidTo(po.getOldValidTo() == null ? null : po.getOldValidTo().format(DATE));
        entity.setNewValidTo(po.getNewValidTo() == null ? null : po.getNewValidTo().format(DATE));
        entity.setReason(po.getReason());
        entity.setApplicant(po.getApplicant());
        entity.setAppliedAt(po.getAppliedAt() == null ? null : po.getAppliedAt().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setReviewer(po.getReviewer());
        entity.setReviewedAt(po.getReviewedAt() == null ? null : po.getReviewedAt().format(DATE));
        entity.setOpinion(po.getOpinion());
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

    public static FePartnerAuthRenewalPO toPO(FePartnerAuthRenewal entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAuthRenewalPO po = new FePartnerAuthRenewalPO();
        po.setId(entity.getId());
        po.setAuthId(entity.getAuthId());
        po.setOldValidTo(parseDate(entity.getOldValidTo(), "原失效日"));
        po.setNewValidTo(parseDate(entity.getNewValidTo(), "续期失效日"));
        po.setReason(entity.getReason());
        po.setApplicant(entity.getApplicant());
        po.setAppliedAt(parseDate(entity.getAppliedAt(), "申请日期"));
        po.setStatus(entity.getStatus());
        po.setReviewer(entity.getReviewer());
        po.setReviewedAt(parseDate(entity.getReviewedAt(), "审批日期"));
        po.setOpinion(entity.getOpinion());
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