package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.infrastructure.persistence.FePartnerReviewPlanPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerReviewPlan 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerReviewPlanConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerReviewPlanConverter() {
    }

    public static FePartnerReviewPlan toDomain(FePartnerReviewPlanPO po) {
        if (po == null) {
            return null;
        }
        FePartnerReviewPlan entity = new FePartnerReviewPlan();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setReviewType(po.getReviewType());
        entity.setLastReviewDate(po.getLastReviewDate() == null ? null : po.getLastReviewDate().format(DATE));
        entity.setNextReviewDate(po.getNextReviewDate() == null ? null : po.getNextReviewDate().format(DATE));
        entity.setReviewer(po.getReviewer());
        entity.setStatus(po.getStatus());
        entity.setResult(po.getResult());
        entity.setScore(po.getScore());
        entity.setNotes(po.getNotes());
        entity.setVersion(po.getVersion());
        entity.setProcessInstId(po.getProcessInstId());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerReviewPlanPO toPO(FePartnerReviewPlan entity) {
        if (entity == null) {
            return null;
        }
        FePartnerReviewPlanPO po = new FePartnerReviewPlanPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setReviewType(entity.getReviewType());
        po.setLastReviewDate(parseDate(entity.getLastReviewDate(), "上次复审日期"));
        po.setNextReviewDate(parseDate(entity.getNextReviewDate(), "下次复审日期"));
        po.setReviewer(entity.getReviewer());
        po.setStatus(entity.getStatus());
        po.setResult(entity.getResult());
        po.setScore(entity.getScore());
        po.setNotes(entity.getNotes());
        po.setVersion(entity.getVersion());
        po.setProcessInstId(entity.getProcessInstId());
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
