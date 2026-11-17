package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerCertification;
import org.flowengine.partner.infrastructure.persistence.FePartnerCertificationPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerCertification 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：validTo 对外 yyyy-MM-dd 文本 ↔ valid_to date 列显式转换（A.43）。
 */
public final class FePartnerCertificationConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerCertificationConverter() {
    }

    public static FePartnerCertification toDomain(FePartnerCertificationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerCertification entity = new FePartnerCertification();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setLevel(po.getLevel());
        entity.setValidTo(po.getValidTo() == null ? null : po.getValidTo().format(DATE));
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

    public static FePartnerCertificationPO toPO(FePartnerCertification entity) {
        if (entity == null) {
            return null;
        }
        FePartnerCertificationPO po = new FePartnerCertificationPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setLevel(entity.getLevel());
        po.setValidTo(parseDate(entity.getValidTo(), "有效期"));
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