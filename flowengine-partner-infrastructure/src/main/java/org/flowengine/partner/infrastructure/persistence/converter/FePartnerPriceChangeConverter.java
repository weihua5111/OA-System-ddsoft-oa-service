package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceChangePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPriceChange 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerPriceChangeConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPriceChangeConverter() {
    }

    public static FePartnerPriceChange toDomain(FePartnerPriceChangePO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceChange entity = new FePartnerPriceChange();
        entity.setId(po.getId());
        entity.setPriceId(po.getPriceId());
        entity.setField(po.getField());
        entity.setOldValue(po.getOldValue());
        entity.setNewValue(po.getNewValue());
        entity.setPromoStart(po.getPromoStart() == null ? null : po.getPromoStart().format(DATE));
        entity.setPromoEnd(po.getPromoEnd() == null ? null : po.getPromoEnd().format(DATE));
        entity.setOldPromoStart(po.getOldPromoStart() == null ? null : po.getOldPromoStart().format(DATE));
        entity.setOldPromoEnd(po.getOldPromoEnd() == null ? null : po.getOldPromoEnd().format(DATE));
        entity.setReason(po.getReason());
        entity.setApplicant(po.getApplicant());
        entity.setAppliedAt(po.getAppliedAt() == null ? null : po.getAppliedAt().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setApprover(po.getApprover());
        entity.setApprovedAt(po.getApprovedAt() == null ? null : po.getApprovedAt().format(DATE));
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

    public static FePartnerPriceChangePO toPO(FePartnerPriceChange entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceChangePO po = new FePartnerPriceChangePO();
        po.setId(entity.getId());
        po.setPriceId(entity.getPriceId());
        po.setField(entity.getField());
        po.setOldValue(entity.getOldValue());
        po.setNewValue(entity.getNewValue());
        po.setPromoStart(parseDate(entity.getPromoStart(), "促销起始日"));
        po.setPromoEnd(parseDate(entity.getPromoEnd(), "促销结束日"));
        po.setOldPromoStart(parseDate(entity.getOldPromoStart(), "原促销起始日"));
        po.setOldPromoEnd(parseDate(entity.getOldPromoEnd(), "原促销结束日"));
        po.setReason(entity.getReason());
        po.setApplicant(entity.getApplicant());
        po.setAppliedAt(parseDate(entity.getAppliedAt(), "申请日期"));
        po.setStatus(entity.getStatus());
        po.setApprover(entity.getApprover());
        po.setApprovedAt(parseDate(entity.getApprovedAt(), "审批日期"));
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