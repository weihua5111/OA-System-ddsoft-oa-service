package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.infrastructure.persistence.FePartnerIntegrationPO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerIntegration 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * lastSyncAt 契约 yyyy-MM-dd HH:mm（demo 时间粒度），实体 String 承接，PO LocalDateTime 落库。
 * status 列存种子 nominal 值留痕（输出派生由服务层 judgeStatus 负责，converter 只透传）。
 * 附录 A.100.19 未列 version ⇒ 不映射 version；syncCount/failCount Long 透传。
 */
public final class FePartnerIntegrationConverter {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private FePartnerIntegrationConverter() {
    }

    public static FePartnerIntegration toDomain(FePartnerIntegrationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerIntegration entity = new FePartnerIntegration();
        entity.setId(po.getId());
        entity.setKind(po.getKind());
        entity.setName(po.getName());
        entity.setDirection(po.getDirection());
        entity.setStatus(po.getStatus());
        entity.setFrequency(po.getFrequency());
        entity.setLastSyncAt(formatDateTime(po.getLastSyncAt()));
        entity.setSyncCount(po.getSyncCount());
        entity.setFailCount(po.getFailCount());
        entity.setEndpoint(po.getEndpoint());
        entity.setEnabled(po.getEnabled());
        entity.setOwner(po.getOwner());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerIntegrationPO toPO(FePartnerIntegration entity) {
        if (entity == null) {
            return null;
        }
        FePartnerIntegrationPO po = new FePartnerIntegrationPO();
        po.setId(entity.getId());
        po.setKind(entity.getKind());
        po.setName(entity.getName());
        po.setDirection(entity.getDirection());
        po.setStatus(entity.getStatus());
        po.setFrequency(entity.getFrequency());
        po.setLastSyncAt(parseDateTime(entity.getLastSyncAt(), "最近同步时间"));
        po.setSyncCount(entity.getSyncCount());
        po.setFailCount(entity.getFailCount());
        po.setEndpoint(entity.getEndpoint());
        po.setEnabled(entity.getEnabled());
        po.setOwner(entity.getOwner());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static String formatDateTime(LocalDateTime value) {
        return value == null ? null : value.format(DATETIME);
    }

    private static LocalDateTime parseDateTime(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm");
        }
    }
}
