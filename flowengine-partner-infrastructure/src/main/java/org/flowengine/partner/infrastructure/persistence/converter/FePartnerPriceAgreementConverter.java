package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceAgreementPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPriceAgreement 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerPriceAgreementConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPriceAgreementConverter() {
    }

    public static FePartnerPriceAgreement toDomain(FePartnerPriceAgreementPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPriceAgreement entity = new FePartnerPriceAgreement();
        entity.setId(po.getId());
        entity.setMaterial(po.getMaterial());
        entity.setSupplier(po.getSupplier());
        entity.setPrice(po.getPrice());
        entity.setTaxRate(po.getTaxRate());
        entity.setCurrency(po.getCurrency());
        entity.setTier(po.getTier());
        entity.setValidFrom(formatDate(po.getValidFrom()));
        entity.setValidTo(formatDate(po.getValidTo()));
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

    public static FePartnerPriceAgreementPO toPO(FePartnerPriceAgreement entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPriceAgreementPO po = new FePartnerPriceAgreementPO();
        po.setId(entity.getId());
        po.setMaterial(entity.getMaterial());
        po.setSupplier(entity.getSupplier());
        po.setPrice(entity.getPrice());
        po.setTaxRate(entity.getTaxRate());
        po.setCurrency(entity.getCurrency());
        po.setTier(entity.getTier());
        po.setValidFrom(parseDate(entity.getValidFrom(), "生效日期"));
        po.setValidTo(parseDate(entity.getValidTo(), "有效期至"));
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