package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.infrastructure.persistence.FePartnerDealRegistrationPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerDealRegistration 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：expectedDate/protectUntil 对外 yyyy-MM-dd 文本 ↔ date 列显式转换（A.44）。
 */
public final class FePartnerDealRegistrationConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerDealRegistrationConverter() {
    }

    public static FePartnerDealRegistration toDomain(FePartnerDealRegistrationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerDealRegistration entity = new FePartnerDealRegistration();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setCustomer(po.getCustomer());
        entity.setProject(po.getProject());
        entity.setAmount(po.getAmount());
        entity.setExpectedDate(po.getExpectedDate() == null ? null : po.getExpectedDate().format(DATE));
        entity.setProtectUntil(po.getProtectUntil() == null ? null : po.getProtectUntil().format(DATE));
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

    public static FePartnerDealRegistrationPO toPO(FePartnerDealRegistration entity) {
        if (entity == null) {
            return null;
        }
        FePartnerDealRegistrationPO po = new FePartnerDealRegistrationPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setCustomer(entity.getCustomer());
        po.setProject(entity.getProject());
        po.setAmount(entity.getAmount());
        po.setExpectedDate(parseDate(entity.getExpectedDate(), "预计成交日期"));
        po.setProtectUntil(parseDate(entity.getProtectUntil(), "保护期截止日期"));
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