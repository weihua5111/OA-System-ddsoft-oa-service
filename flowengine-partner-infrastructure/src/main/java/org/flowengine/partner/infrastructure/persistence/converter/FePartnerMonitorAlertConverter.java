package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.infrastructure.persistence.FePartnerMonitorAlertPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerMonitorAlert 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * triggeredAt/resolvedAt 契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerMonitorAlertConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerMonitorAlertConverter() {
    }

    public static FePartnerMonitorAlert toDomain(FePartnerMonitorAlertPO po) {
        if (po == null) {
            return null;
        }
        FePartnerMonitorAlert entity = new FePartnerMonitorAlert();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setSource(po.getSource());
        entity.setLevel(po.getLevel());
        entity.setTitle(po.getTitle());
        entity.setDetail(po.getDetail());
        entity.setStatus(po.getStatus());
        entity.setTriggeredAt(formatDate(po.getTriggeredAt()));
        entity.setHandler(po.getHandler());
        entity.setResolveNote(po.getResolveNote());
        entity.setResolvedAt(formatDate(po.getResolvedAt()));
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

    public static FePartnerMonitorAlertPO toPO(FePartnerMonitorAlert entity) {
        if (entity == null) {
            return null;
        }
        FePartnerMonitorAlertPO po = new FePartnerMonitorAlertPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setSource(entity.getSource());
        po.setLevel(entity.getLevel());
        po.setTitle(entity.getTitle());
        po.setDetail(entity.getDetail());
        po.setStatus(entity.getStatus());
        po.setTriggeredAt(parseDate(entity.getTriggeredAt(), "触发日期"));
        po.setHandler(entity.getHandler());
        po.setResolveNote(entity.getResolveNote());
        po.setResolvedAt(parseDate(entity.getResolvedAt(), "解除日期"));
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