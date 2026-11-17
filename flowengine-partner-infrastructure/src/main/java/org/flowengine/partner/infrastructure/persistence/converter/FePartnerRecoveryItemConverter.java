package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.infrastructure.persistence.FePartnerRecoveryItemPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerRecoveryItem 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * settledAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。amount/quantity 透传。
 */
public final class FePartnerRecoveryItemConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerRecoveryItemConverter() {
    }

    public static FePartnerRecoveryItem toDomain(FePartnerRecoveryItemPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRecoveryItem entity = new FePartnerRecoveryItem();
        entity.setId(po.getId());
        entity.setExitId(po.getExitId());
        entity.setPartnerId(po.getPartnerId());
        entity.setType(po.getType());
        entity.setName(po.getName());
        entity.setQuantity(po.getQuantity());
        entity.setAmount(po.getAmount());
        entity.setStatus(po.getStatus());
        entity.setHandler(po.getHandler());
        entity.setNote(po.getNote());
        entity.setSettledAt(formatDate(po.getSettledAt()));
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

    public static FePartnerRecoveryItemPO toPO(FePartnerRecoveryItem entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRecoveryItemPO po = new FePartnerRecoveryItemPO();
        po.setId(entity.getId());
        po.setExitId(entity.getExitId());
        po.setPartnerId(entity.getPartnerId());
        po.setType(entity.getType());
        po.setName(entity.getName());
        po.setQuantity(entity.getQuantity());
        po.setAmount(entity.getAmount());
        po.setStatus(entity.getStatus());
        po.setHandler(entity.getHandler());
        po.setNote(entity.getNote());
        po.setSettledAt(parseDate(entity.getSettledAt(), "结清日期"));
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