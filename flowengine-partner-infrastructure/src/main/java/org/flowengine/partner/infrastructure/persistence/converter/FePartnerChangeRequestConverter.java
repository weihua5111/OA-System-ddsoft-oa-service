package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeRequestPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerChangeRequest 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * submittedAt/approvedAt/implementedAt/effectiveDate 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 * 附录 A.100.21 未列 version ⇒ 不映射 version；operator 只校验不落库（实体无该字段）。
 */
public final class FePartnerChangeRequestConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerChangeRequestConverter() {
    }

    public static FePartnerChangeRequest toDomain(FePartnerChangeRequestPO po) {
        if (po == null) {
            return null;
        }
        FePartnerChangeRequest entity = new FePartnerChangeRequest();
        entity.setId(po.getId());
        entity.setChangeNo(po.getChangeNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setType(po.getType());
        entity.setCategory(po.getCategory());
        entity.setTitle(po.getTitle());
        entity.setFieldName(po.getFieldName());
        entity.setOldValue(po.getOldValue());
        entity.setNewValue(po.getNewValue());
        entity.setReason(po.getReason());
        entity.setImpact(po.getImpact());
        entity.setSubmitter(po.getSubmitter());
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setStatus(po.getStatus());
        entity.setApprover(po.getApprover());
        entity.setOpinion(po.getOpinion());
        entity.setApprovedAt(formatDate(po.getApprovedAt()));
        entity.setImplementedAt(formatDate(po.getImplementedAt()));
        entity.setEffectiveDate(formatDate(po.getEffectiveDate()));
        entity.setImplementNote(po.getImplementNote());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerChangeRequestPO toPO(FePartnerChangeRequest entity) {
        if (entity == null) {
            return null;
        }
        FePartnerChangeRequestPO po = new FePartnerChangeRequestPO();
        po.setId(entity.getId());
        po.setChangeNo(entity.getChangeNo());
        po.setPartnerId(entity.getPartnerId());
        po.setType(entity.getType());
        po.setCategory(entity.getCategory());
        po.setTitle(entity.getTitle());
        po.setFieldName(entity.getFieldName());
        po.setOldValue(entity.getOldValue());
        po.setNewValue(entity.getNewValue());
        po.setReason(entity.getReason());
        po.setImpact(entity.getImpact());
        po.setSubmitter(entity.getSubmitter());
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "提交日期"));
        po.setStatus(entity.getStatus());
        po.setApprover(entity.getApprover());
        po.setOpinion(entity.getOpinion());
        po.setApprovedAt(parseDate(entity.getApprovedAt(), "审批日期"));
        po.setImplementedAt(parseDate(entity.getImplementedAt(), "实施日期"));
        po.setEffectiveDate(parseDate(entity.getEffectiveDate(), "生效日期"));
        po.setImplementNote(entity.getImplementNote());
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
