package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerChannelOrderPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerChannelOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）。
 */
public final class FePartnerChannelOrderConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerChannelOrderConverter() {
    }

    public static FePartnerChannelOrder toDomain(FePartnerChannelOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerChannelOrder entity = new FePartnerChannelOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setAuthId(po.getAuthId());
        entity.setRegion(po.getRegion());
        entity.setLine(po.getLine());
        entity.setAmount(po.getAmount());
        entity.setOrderDate(po.getOrderDate() == null ? null : po.getOrderDate().format(DATE));
        entity.setSettleStatus(po.getSettleStatus());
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

    public static FePartnerChannelOrderPO toPO(FePartnerChannelOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerChannelOrderPO po = new FePartnerChannelOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setPartnerId(entity.getPartnerId());
        po.setAuthId(entity.getAuthId());
        po.setRegion(entity.getRegion());
        po.setLine(entity.getLine());
        po.setAmount(entity.getAmount());
        po.setOrderDate(parseDate(entity.getOrderDate(), "下单日期"));
        po.setSettleStatus(entity.getSettleStatus());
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