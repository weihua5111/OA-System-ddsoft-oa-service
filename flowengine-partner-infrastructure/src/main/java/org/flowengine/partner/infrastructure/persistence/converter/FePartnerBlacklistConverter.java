package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.infrastructure.persistence.FePartnerBlacklistPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerBlacklist 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 * release_time 是内部留痕列（LocalDateTime 直传），不进对外 DTO。
 */
public final class FePartnerBlacklistConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerBlacklistConverter() {
    }

    public static FePartnerBlacklist toDomain(FePartnerBlacklistPO po) {
        if (po == null) {
            return null;
        }
        FePartnerBlacklist entity = new FePartnerBlacklist();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPartnerName(po.getPartnerName());
        entity.setType(po.getType());
        entity.setReason(po.getReason());
        entity.setEffectiveDate(po.getEffectiveDate() == null ? null : po.getEffectiveDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setScope(po.getScope());
        entity.setReleaseReason(po.getReleaseReason());
        entity.setReleaseBy(po.getReleaseBy());
        entity.setReleaseTime(po.getReleaseTime());
        entity.setProcessInstId(po.getProcessInstId());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerBlacklistPO toPO(FePartnerBlacklist entity) {
        if (entity == null) {
            return null;
        }
        FePartnerBlacklistPO po = new FePartnerBlacklistPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPartnerName(entity.getPartnerName());
        po.setType(entity.getType());
        po.setReason(entity.getReason());
        po.setEffectiveDate(parseDate(entity.getEffectiveDate(), "生效日期"));
        po.setStatus(entity.getStatus());
        po.setScope(entity.getScope());
        po.setReleaseReason(entity.getReleaseReason());
        po.setReleaseBy(entity.getReleaseBy());
        po.setReleaseTime(entity.getReleaseTime());
        po.setProcessInstId(entity.getProcessInstId());
        po.setVersion(entity.getVersion());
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