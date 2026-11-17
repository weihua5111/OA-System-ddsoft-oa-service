package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.infrastructure.persistence.FePartnerQbrReviewPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerQbrReview 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * reviewDate 契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * items 是 text JSON 文本，原样映射（形状校验在应用层）。
 */
public final class FePartnerQbrReviewConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerQbrReviewConverter() {
    }

    public static FePartnerQbrReview toDomain(FePartnerQbrReviewPO po) {
        if (po == null) {
            return null;
        }
        FePartnerQbrReview entity = new FePartnerQbrReview();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setReviewDate(po.getReviewDate() == null ? null : po.getReviewDate().format(DATE));
        entity.setAttendees(po.getAttendees());
        entity.setScore(po.getScore());
        entity.setStatus(po.getStatus());
        entity.setSummary(po.getSummary());
        entity.setItems(po.getItems());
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

    public static FePartnerQbrReviewPO toPO(FePartnerQbrReview entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQbrReviewPO po = new FePartnerQbrReviewPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setReviewDate(parseDate(entity.getReviewDate()));
        po.setAttendees(entity.getAttendees());
        po.setScore(entity.getScore());
        po.setStatus(entity.getStatus());
        po.setSummary(entity.getSummary());
        po.setItems(entity.getItems());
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

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException("评审日期格式不正确，应为 yyyy-MM-dd");
        }
    }
}
