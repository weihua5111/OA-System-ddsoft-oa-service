package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.infrastructure.persistence.FePartnerEcoCertPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerEcoCert 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：validFrom/validTo 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.100.9）。
 */
public final class FePartnerEcoCertConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerEcoCertConverter() {
    }

    public static FePartnerEcoCert toDomain(FePartnerEcoCertPO po) {
        if (po == null) {
            return null;
        }
        FePartnerEcoCert entity = new FePartnerEcoCert();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setLevel(po.getLevel());
        entity.setStatus(po.getStatus());
        entity.setValidFrom(po.getValidFrom() == null ? null : po.getValidFrom().format(DATE));
        entity.setValidTo(po.getValidTo() == null ? null : po.getValidTo().format(DATE));
        entity.setCertifiedBy(po.getCertifiedBy());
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

    public static FePartnerEcoCertPO toPO(FePartnerEcoCert entity) {
        if (entity == null) {
            return null;
        }
        FePartnerEcoCertPO po = new FePartnerEcoCertPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setLevel(entity.getLevel());
        po.setStatus(entity.getStatus());
        po.setValidFrom(parseDate(entity.getValidFrom(), "生效日期"));
        po.setValidTo(parseDate(entity.getValidTo(), "失效日期"));
        po.setCertifiedBy(entity.getCertifiedBy());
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