package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditPlanPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerAuditPlan 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * plannedDate/actualDate 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerAuditPlanConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerAuditPlanConverter() {
    }

    public static FePartnerAuditPlan toDomain(FePartnerAuditPlanPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAuditPlan entity = new FePartnerAuditPlan();
        entity.setId(po.getId());
        entity.setAuditNo(po.getAuditNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setType(po.getType());
        entity.setScope(po.getScope());
        entity.setPlannedDate(formatDate(po.getPlannedDate()));
        entity.setActualDate(formatDate(po.getActualDate()));
        entity.setAuditor(po.getAuditor());
        entity.setStatus(po.getStatus());
        entity.setScore(po.getScore());
        entity.setConclusion(po.getConclusion());
        entity.setCancelReason(po.getCancelReason());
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

    public static FePartnerAuditPlanPO toPO(FePartnerAuditPlan entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAuditPlanPO po = new FePartnerAuditPlanPO();
        po.setId(entity.getId());
        po.setAuditNo(entity.getAuditNo());
        po.setPartnerId(entity.getPartnerId());
        po.setType(entity.getType());
        po.setScope(entity.getScope());
        po.setPlannedDate(parseDate(entity.getPlannedDate(), "计划日期"));
        po.setActualDate(parseDate(entity.getActualDate(), "实际审核日期"));
        po.setAuditor(entity.getAuditor());
        po.setStatus(entity.getStatus());
        po.setScore(entity.getScore());
        po.setConclusion(entity.getConclusion());
        po.setCancelReason(entity.getCancelReason());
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