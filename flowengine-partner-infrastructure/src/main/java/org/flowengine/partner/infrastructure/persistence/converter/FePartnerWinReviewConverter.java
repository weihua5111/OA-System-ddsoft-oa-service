package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerWinReview;
import org.flowengine.partner.infrastructure.persistence.FePartnerWinReviewPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerWinReview 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：createdAt 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerWinReviewConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerWinReviewConverter() {
    }

    public static FePartnerWinReview toDomain(FePartnerWinReviewPO po) {
        if (po == null) {
            return null;
        }
        FePartnerWinReview entity = new FePartnerWinReview();
        entity.setId(po.getId());
        entity.setOppId(po.getOppId());
        entity.setResult(po.getResult());
        entity.setAmount(po.getAmount());
        entity.setReason(po.getReason());
        entity.setLessons(po.getLessons());
        entity.setReviewer(po.getReviewer());
        entity.setCreatedAt(po.getCreatedAt() == null ? null : po.getCreatedAt().format(DATE));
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

    public static FePartnerWinReviewPO toPO(FePartnerWinReview entity) {
        if (entity == null) {
            return null;
        }
        FePartnerWinReviewPO po = new FePartnerWinReviewPO();
        po.setId(entity.getId());
        po.setOppId(entity.getOppId());
        po.setResult(entity.getResult());
        po.setAmount(entity.getAmount());
        po.setReason(entity.getReason());
        po.setLessons(entity.getLessons());
        po.setReviewer(entity.getReviewer());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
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