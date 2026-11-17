package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditFindingPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerAuditFinding 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * openedAt/dueDate/verifiedAt/closedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerAuditFindingConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerAuditFindingConverter() {
    }

    public static FePartnerAuditFinding toDomain(FePartnerAuditFindingPO po) {
        if (po == null) {
            return null;
        }
        FePartnerAuditFinding entity = new FePartnerAuditFinding();
        entity.setId(po.getId());
        entity.setFindingNo(po.getFindingNo());
        entity.setAuditId(po.getAuditId());
        entity.setPartnerId(po.getPartnerId());
        entity.setSeverity(po.getSeverity());
        entity.setCategory(po.getCategory());
        entity.setDescription(po.getDescription());
        entity.setStatus(po.getStatus());
        entity.setOwner(po.getOwner());
        entity.setOpenedAt(formatDate(po.getOpenedAt()));
        entity.setDueDate(formatDate(po.getDueDate()));
        entity.setRectifyNote(po.getRectifyNote());
        entity.setVerifier(po.getVerifier());
        entity.setVerifiedAt(formatDate(po.getVerifiedAt()));
        entity.setClosedAt(formatDate(po.getClosedAt()));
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

    public static FePartnerAuditFindingPO toPO(FePartnerAuditFinding entity) {
        if (entity == null) {
            return null;
        }
        FePartnerAuditFindingPO po = new FePartnerAuditFindingPO();
        po.setId(entity.getId());
        po.setFindingNo(entity.getFindingNo());
        po.setAuditId(entity.getAuditId());
        po.setPartnerId(entity.getPartnerId());
        po.setSeverity(entity.getSeverity());
        po.setCategory(entity.getCategory());
        po.setDescription(entity.getDescription());
        po.setStatus(entity.getStatus());
        po.setOwner(entity.getOwner());
        po.setOpenedAt(parseDate(entity.getOpenedAt(), "登记日期"));
        po.setDueDate(parseDate(entity.getDueDate(), "整改期限"));
        po.setRectifyNote(entity.getRectifyNote());
        po.setVerifier(entity.getVerifier());
        po.setVerifiedAt(parseDate(entity.getVerifiedAt(), "验证日期"));
        po.setClosedAt(parseDate(entity.getClosedAt(), "关闭日期"));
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