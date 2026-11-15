package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerPaymentPlan;
import org.flowengine.partner.infrastructure.persistence.FePartnerPaymentPlanPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerPaymentPlan 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerPaymentPlanConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerPaymentPlanConverter() {
    }

    public static FePartnerPaymentPlan toDomain(FePartnerPaymentPlanPO po) {
        if (po == null) {
            return null;
        }
        FePartnerPaymentPlan entity = new FePartnerPaymentPlan();
        entity.setId(po.getId());
        entity.setInvoiceId(po.getInvoiceId());
        entity.setPartnerId(po.getPartnerId());
        entity.setAmount(po.getAmount());
        entity.setMethod(po.getMethod());
        entity.setStatus(po.getStatus());
        entity.setAppliedBy(po.getAppliedBy());
        entity.setAppliedAt(po.getAppliedAt() == null ? null : po.getAppliedAt().format(DATE));
        entity.setTrail(po.getTrail());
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

    public static FePartnerPaymentPlanPO toPO(FePartnerPaymentPlan entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPaymentPlanPO po = new FePartnerPaymentPlanPO();
        po.setId(entity.getId());
        po.setInvoiceId(entity.getInvoiceId());
        po.setPartnerId(entity.getPartnerId());
        po.setAmount(entity.getAmount());
        po.setMethod(entity.getMethod());
        po.setStatus(entity.getStatus());
        po.setAppliedBy(entity.getAppliedBy());
        po.setAppliedAt(parseDate(entity.getAppliedAt(), "申请日期"));
        po.setTrail(entity.getTrail());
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