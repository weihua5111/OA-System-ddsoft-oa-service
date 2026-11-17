package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.infrastructure.persistence.FePartnerTrainingPlanPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerTrainingPlan 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * targetDate/createdAt/completedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 * 派生逾期字段（isPlanOverdue/planOverdueDays）不落库，转换不搬运。
 */
public final class FePartnerTrainingPlanConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerTrainingPlanConverter() {
    }

    public static FePartnerTrainingPlan toDomain(FePartnerTrainingPlanPO po) {
        if (po == null) {
            return null;
        }
        FePartnerTrainingPlan entity = new FePartnerTrainingPlan();
        entity.setId(po.getId());
        entity.setPlanNo(po.getPlanNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setCourseId(po.getCourseId());
        entity.setOwner(po.getOwner());
        entity.setTargetDate(formatDate(po.getTargetDate()));
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(formatDate(po.getCreatedAt()));
        entity.setCompletedAt(formatDate(po.getCompletedAt()));
        entity.setNote(po.getNote());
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

    public static FePartnerTrainingPlanPO toPO(FePartnerTrainingPlan entity) {
        if (entity == null) {
            return null;
        }
        FePartnerTrainingPlanPO po = new FePartnerTrainingPlanPO();
        po.setId(entity.getId());
        po.setPlanNo(entity.getPlanNo());
        po.setPartnerId(entity.getPartnerId());
        po.setCourseId(entity.getCourseId());
        po.setOwner(entity.getOwner());
        po.setTargetDate(parseDate(entity.getTargetDate(), "目标完成日期"));
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseDate(entity.getCreatedAt(), "创建日期"));
        po.setCompletedAt(parseDate(entity.getCompletedAt(), "完成日期"));
        po.setNote(entity.getNote());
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