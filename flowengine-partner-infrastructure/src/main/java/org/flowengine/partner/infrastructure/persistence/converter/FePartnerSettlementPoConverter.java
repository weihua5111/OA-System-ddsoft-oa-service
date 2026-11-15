package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerSettlementPo;
import org.flowengine.partner.infrastructure.persistence.FePartnerSettlementPoPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerSettlementPo 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerSettlementPoConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerSettlementPoConverter() {
    }

    public static FePartnerSettlementPo toDomain(FePartnerSettlementPoPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSettlementPo entity = new FePartnerSettlementPo();
        entity.setId(po.getId());
        entity.setPoNo(po.getPoNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setItemName(po.getItemName());
        entity.setQty(po.getQty());
        entity.setUnitPrice(po.getUnitPrice());
        entity.setTaxRate(po.getTaxRate());
        entity.setPoDate(po.getPoDate() == null ? null : po.getPoDate().format(DATE));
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

    public static FePartnerSettlementPoPO toPO(FePartnerSettlementPo entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSettlementPoPO po = new FePartnerSettlementPoPO();
        po.setId(entity.getId());
        po.setPoNo(entity.getPoNo());
        po.setPartnerId(entity.getPartnerId());
        po.setItemName(entity.getItemName());
        po.setQty(entity.getQty());
        po.setUnitPrice(entity.getUnitPrice());
        po.setTaxRate(entity.getTaxRate());
        po.setPoDate(parseDate(entity.getPoDate(), "下单日期"));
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