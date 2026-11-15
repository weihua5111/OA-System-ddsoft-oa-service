package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.infrastructure.persistence.FePartnerInvitationPO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerInvitation 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * expireTime 是 timestamp 列：对外 yyyy-MM-dd HH:mm:ss；入参兼容前端表单的 yyyy-MM-dd（补零点）。
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerInvitationConverter {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerInvitationConverter() {
    }

    public static FePartnerInvitation toDomain(FePartnerInvitationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerInvitation entity = new FePartnerInvitation();
        entity.setId(po.getId());
        entity.setInviteNo(po.getInviteNo());
        entity.setPartnerName(po.getPartnerName());
        entity.setRoleType(po.getRoleType());
        entity.setInviteeContact(po.getInviteeContact());
        entity.setInviteePhone(po.getInviteePhone());
        entity.setToken(po.getToken());
        entity.setExpireTime(po.getExpireTime() == null ? null : po.getExpireTime().format(DATETIME));
        entity.setStatus(po.getStatus());
        entity.setInviterName(po.getInviterName());
        entity.setInviterId(po.getInviterId());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerInvitationPO toPO(FePartnerInvitation entity) {
        if (entity == null) {
            return null;
        }
        FePartnerInvitationPO po = new FePartnerInvitationPO();
        po.setId(entity.getId());
        po.setInviteNo(entity.getInviteNo());
        po.setPartnerName(entity.getPartnerName());
        po.setRoleType(entity.getRoleType());
        po.setInviteeContact(entity.getInviteeContact());
        po.setInviteePhone(entity.getInviteePhone());
        po.setToken(entity.getToken());
        po.setExpireTime(parseExpireTime(entity.getExpireTime()));
        po.setStatus(entity.getStatus());
        po.setInviterName(entity.getInviterName());
        po.setInviterId(entity.getInviterId());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static LocalDateTime parseExpireTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed, DATETIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试日期口径（前端表单只给 yyyy-MM-dd）
        }
        try {
            return LocalDate.parse(trimmed, DATE).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new ServiceException("过期时间格式不正确，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }
}