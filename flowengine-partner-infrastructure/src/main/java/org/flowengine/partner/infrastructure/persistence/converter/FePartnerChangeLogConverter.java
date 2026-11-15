package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeLogPO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerChangeLog 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 时间戳口径在边界显式转换：契约 yyyy-MM-dd HH:mm:ss，实体 String 承接，PO LocalDateTime 落库；
 * createTime（变更时间）格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerChangeLogConverter {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerChangeLogConverter() {
    }

    public static FePartnerChangeLog toDomain(FePartnerChangeLogPO po) {
        if (po == null) {
            return null;
        }
        FePartnerChangeLog entity = new FePartnerChangeLog();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setChangeType(po.getChangeType());
        entity.setFieldName(po.getFieldName());
        entity.setOldValue(po.getOldValue());
        entity.setNewValue(po.getNewValue());
        entity.setOperator(po.getOperator());
        entity.setCreateTime(po.getCreateTime() == null ? null : po.getCreateTime().format(DATETIME));
        entity.setVersion(po.getVersion());
        entity.setReasonCode(po.getReasonCode());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerChangeLogPO toPO(FePartnerChangeLog entity) {
        if (entity == null) {
            return null;
        }
        FePartnerChangeLogPO po = new FePartnerChangeLogPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setChangeType(entity.getChangeType());
        po.setFieldName(entity.getFieldName());
        po.setOldValue(entity.getOldValue());
        po.setNewValue(entity.getNewValue());
        po.setOperator(entity.getOperator());
        po.setCreateTime(parseDateTime(entity.getCreateTime(), "变更时间"));
        po.setVersion(entity.getVersion());
        po.setReasonCode(entity.getReasonCode());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static LocalDateTime parseDateTime(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}