package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.infrastructure.persistence.FePartnerFollowPO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerFollow 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 时间戳口径在边界显式转换：契约 yyyy-MM-dd HH:mm:ss，实体 String 承接，PO LocalDateTime 落库；
 * createTime（跟进时间）与 nextTime 同口径；格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerFollowConverter {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerFollowConverter() {
    }

    public static FePartnerFollow toDomain(FePartnerFollowPO po) {
        if (po == null) {
            return null;
        }
        FePartnerFollow entity = new FePartnerFollow();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setFollowType(po.getFollowType());
        entity.setContent(po.getContent());
        entity.setNextPlan(po.getNextPlan());
        entity.setNextTime(po.getNextTime() == null ? null : po.getNextTime().format(DATETIME));
        entity.setFollowerName(po.getFollowerName());
        entity.setCreateTime(po.getCreateTime() == null ? null : po.getCreateTime().format(DATETIME));
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerFollowPO toPO(FePartnerFollow entity) {
        if (entity == null) {
            return null;
        }
        FePartnerFollowPO po = new FePartnerFollowPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setFollowType(entity.getFollowType());
        po.setContent(entity.getContent());
        po.setNextPlan(entity.getNextPlan());
        po.setNextTime(parseDateTime(entity.getNextTime(), "下次跟进时间"));
        po.setFollowerName(entity.getFollowerName());
        po.setCreateTime(parseDateTime(entity.getCreateTime(), "跟进时间"));
        po.setVersion(entity.getVersion());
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