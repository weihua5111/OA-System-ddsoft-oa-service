package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuthorizationPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerAuthorization 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：日期口径在边界显式转换（契约 yyyy-MM-dd，实体 String，PO LocalDate）；
 * updatedBy/updatedAt ↔ bizUpdatedBy/bizUpdatedAt；partnerName 展示冗余不映射。
 */
public final class FePartnerAuthorizationConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerAuthorizationConverter() {
    }

    public static FePartnerAuthorization toDomain(FePartnerAuthorizationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAuthorization entity = new FePartnerAuthorization();
        entity.setId(po.getId());
        entity.setAuthNo(po.getAuthNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setGrade(po.getGrade());
        entity.setRegions(po.getRegions());
        entity.setLines(po.getLines());
        entity.setValidFrom(po.getValidFrom() == null ? null : po.getValidFrom().format(DATE));
        entity.setValidTo(po.getValidTo() == null ? null : po.getValidTo().format(DATE));
        entity.setCreditLimit(po.getCreditLimit());
        entity.setStatus(po.getStatus());
        entity.setSuspendReason(po.getSuspendReason());
        entity.setTerminateReason(po.getTerminateReason());
        entity.setUpdatedBy(po.getBizUpdatedBy());
        entity.setUpdatedAt(po.getBizUpdatedAt());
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

    public static FePartnerAuthorizationPO toPO(FePartnerAuthorization entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAuthorizationPO po = new FePartnerAuthorizationPO();
        po.setId(entity.getId());
        po.setAuthNo(entity.getAuthNo());
        po.setPartnerId(entity.getPartnerId());
        po.setGrade(entity.getGrade());
        po.setRegions(entity.getRegions());
        po.setLines(entity.getLines());
        po.setValidFrom(parseDate(entity.getValidFrom(), "授权生效日"));
        po.setValidTo(parseDate(entity.getValidTo(), "授权失效日"));
        po.setCreditLimit(entity.getCreditLimit());
        po.setStatus(entity.getStatus());
        po.setSuspendReason(entity.getSuspendReason());
        po.setTerminateReason(entity.getTerminateReason());
        po.setBizUpdatedBy(entity.getUpdatedBy());
        po.setBizUpdatedAt(entity.getUpdatedAt());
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