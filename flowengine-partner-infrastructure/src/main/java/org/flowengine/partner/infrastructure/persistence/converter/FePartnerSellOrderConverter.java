package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.infrastructure.persistence.FePartnerSellOrderPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerSellOrder 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）；
 * 实体 date ↔ PO orderDate（order_date 列）。
 */
public final class FePartnerSellOrderConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerSellOrderConverter() {
    }

    public static FePartnerSellOrder toDomain(FePartnerSellOrderPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSellOrder entity = new FePartnerSellOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setDealer(po.getDealer());
        entity.setAmount(po.getAmount());
        entity.setDate(po.getOrderDate() == null ? null : po.getOrderDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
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

    public static FePartnerSellOrderPO toPO(FePartnerSellOrder entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSellOrderPO po = new FePartnerSellOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setDealer(entity.getDealer());
        po.setAmount(entity.getAmount());
        po.setOrderDate(parseDate(entity.getDate(), "订单日期"));
        po.setStatus(entity.getStatus());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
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