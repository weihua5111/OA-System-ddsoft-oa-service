package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.infrastructure.persistence.FePartnerAsnPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerAsn 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerAsnConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerAsnConverter() {
    }

    public static FePartnerAsn toDomain(FePartnerAsnPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAsn entity = new FePartnerAsn();
        entity.setId(po.getId());
        entity.setAsnNo(po.getAsnNo());
        entity.setPoId(po.getPoId());
        entity.setPartnerId(po.getPartnerId());
        entity.setShipDate(po.getShipDate() == null ? null : po.getShipDate().format(DATE));
        entity.setEta(po.getEta() == null ? null : po.getEta().format(DATE));
        entity.setItems(po.getItems());
        entity.setStatus(po.getStatus());
        entity.setReceivedQty(po.getReceivedQty());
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

    public static FePartnerAsnPO toPO(FePartnerAsn entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAsnPO po = new FePartnerAsnPO();
        po.setId(entity.getId());
        po.setAsnNo(entity.getAsnNo());
        po.setPoId(entity.getPoId());
        po.setPartnerId(entity.getPartnerId());
        po.setShipDate(parseDate(entity.getShipDate(), "发运日期"));
        po.setEta(parseDate(entity.getEta(), "预计到货日期"));
        po.setItems(entity.getItems());
        po.setStatus(entity.getStatus());
        po.setReceivedQty(entity.getReceivedQty());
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
