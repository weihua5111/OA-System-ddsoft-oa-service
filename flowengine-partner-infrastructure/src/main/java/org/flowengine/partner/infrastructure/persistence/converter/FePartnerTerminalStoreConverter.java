package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.infrastructure.persistence.FePartnerTerminalStorePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerTerminalStore 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerTerminalStoreConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerTerminalStoreConverter() {
    }

    public static FePartnerTerminalStore toDomain(FePartnerTerminalStorePO po) {
        if (po == null) {
            return null;
        }
        FePartnerTerminalStore entity = new FePartnerTerminalStore();
        entity.setId(po.getId());
        entity.setStoreNo(po.getStoreNo());
        entity.setName(po.getName());
        entity.setPartnerId(po.getPartnerId());
        entity.setRegion(po.getRegion());
        entity.setCity(po.getCity());
        entity.setType(po.getType());
        entity.setStatus(po.getStatus());
        entity.setCoveredSkus(po.getCoveredSkus());
        entity.setTargetSkus(po.getTargetSkus());
        entity.setLines(po.getLines());
        entity.setOpenedAt(po.getOpenedAt() == null ? null : po.getOpenedAt().format(DATE));
        entity.setLastOrderAt(po.getLastOrderAt() == null ? null : po.getLastOrderAt().format(DATE));
        entity.setCloseReason(po.getCloseReason());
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

    public static FePartnerTerminalStorePO toPO(FePartnerTerminalStore entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTerminalStorePO po = new FePartnerTerminalStorePO();
        po.setId(entity.getId());
        po.setStoreNo(entity.getStoreNo());
        po.setName(entity.getName());
        po.setPartnerId(entity.getPartnerId());
        po.setRegion(entity.getRegion());
        po.setCity(entity.getCity());
        po.setType(entity.getType());
        po.setStatus(entity.getStatus());
        po.setCoveredSkus(entity.getCoveredSkus());
        po.setTargetSkus(entity.getTargetSkus());
        po.setLines(entity.getLines());
        po.setOpenedAt(parseDate(entity.getOpenedAt(), "开店日期"));
        po.setLastOrderAt(parseDate(entity.getLastOrderAt(), "最近报单日期"));
        po.setCloseReason(entity.getCloseReason());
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