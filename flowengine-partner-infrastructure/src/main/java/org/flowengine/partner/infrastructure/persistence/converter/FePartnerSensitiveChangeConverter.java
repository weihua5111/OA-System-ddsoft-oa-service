package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.infrastructure.persistence.FePartnerSensitiveChangePO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerSensitiveChange 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 *
 * <p><b>日期格式（demo 逐字）</b>：submitTime / approveTime 输出 yyyy-MM-dd，
 * effectAt 输出 yyyy-MM-dd HH:mm；DDL 是 timestamp 列，PO LocalDateTime 落库。
 * toPO <b>宽解析</b>：yyyy-MM-dd / yyyy-MM-dd HH:mm / yyyy-MM-dd HH:mm:ss 都接受
 * （前端可能回传完整时间戳），纯日期按当日零点落库；全不匹配才报中文业务异常。
 */
public final class FePartnerSensitiveChangeConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerSensitiveChangeConverter() {
    }

    public static FePartnerSensitiveChange toDomain(FePartnerSensitiveChangePO po) {
        if (po == null) {
            return null;
        }
        FePartnerSensitiveChange entity = new FePartnerSensitiveChange();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setFieldType(po.getFieldType());
        entity.setOldValue(po.getOldValue());
        entity.setNewValue(po.getNewValue());
        entity.setReason(po.getReason());
        entity.setSubmitter(po.getSubmitter());
        entity.setSubmitTime(po.getSubmitTime() == null ? null : po.getSubmitTime().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setApprover(po.getApprover());
        entity.setApproveTime(po.getApproveTime() == null ? null : po.getApproveTime().format(DATE));
        entity.setDualConfirmed(po.getDualConfirmed());
        entity.setNotifyOldContact(po.getNotifyOldContact());
        entity.setCoolingHours(po.getCoolingHours());
        entity.setEffectAt(po.getEffectAt() == null ? null : po.getEffectAt().format(MINUTE));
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

    public static FePartnerSensitiveChangePO toPO(FePartnerSensitiveChange entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSensitiveChangePO po = new FePartnerSensitiveChangePO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setFieldType(entity.getFieldType());
        po.setOldValue(entity.getOldValue());
        po.setNewValue(entity.getNewValue());
        po.setReason(entity.getReason());
        po.setSubmitter(entity.getSubmitter());
        po.setSubmitTime(parseLenient(entity.getSubmitTime(), "申请时间"));
        po.setStatus(entity.getStatus());
        po.setApprover(entity.getApprover());
        po.setApproveTime(parseLenient(entity.getApproveTime(), "审批时间"));
        po.setDualConfirmed(entity.getDualConfirmed());
        po.setNotifyOldContact(entity.getNotifyOldContact());
        po.setCoolingHours(entity.getCoolingHours());
        po.setEffectAt(parseLenient(entity.getEffectAt(), "生效时间"));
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

    /** 宽解析：秒级 / 分钟级 / 纯日期都接受；空返回 null（effectAt='' 是初始态），非法报中文业务异常 */
    private static LocalDateTime parseLenient(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed, DATETIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试分钟级
        }
        try {
            return LocalDateTime.parse(trimmed, MINUTE);
        } catch (DateTimeParseException ignored) {
            // 继续尝试纯日期
        }
        try {
            return LocalDate.parse(trimmed, DATE).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm");
        }
    }
}
