package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.infrastructure.persistence.FePartnerServiceTicketPO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerServiceTicket 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * createdAt/respondedAt/resolvedAt/closedAt 契约精确到分钟 yyyy-MM-dd HH:mm，
 * 实体 String 承接，PO LocalDateTime（timestamp 列）落库；
 * kbIds/satisfaction 是 text JSON 文本，原样映射（形状校验在应用层）。
 * demo 字段 desc ↔ 列 ticket_desc（SQL 保留字）在此显式映射。
 * 派生字段（responseDue/resolveDue/超时旗标/剩余小时/sla）不落库，不参与映射。
 */
public final class FePartnerServiceTicketConverter {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private FePartnerServiceTicketConverter() {
    }

    public static FePartnerServiceTicket toDomain(FePartnerServiceTicketPO po) {
        if (po == null) {
            return null;
        }
        FePartnerServiceTicket entity = new FePartnerServiceTicket();
        entity.setId(po.getId());
        entity.setTicketNo(po.getTicketNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setCategory(po.getCategory());
        entity.setPriority(po.getPriority());
        entity.setTitle(po.getTitle());
        entity.setDesc(po.getTicketDesc());
        entity.setStatus(po.getStatus());
        entity.setCreatedAt(formatMinute(po.getCreatedAt()));
        entity.setAssignee(po.getAssignee());
        entity.setRespondedAt(formatMinute(po.getRespondedAt()));
        entity.setResolvedAt(formatMinute(po.getResolvedAt()));
        entity.setClosedAt(formatMinute(po.getClosedAt()));
        entity.setResolution(po.getResolution());
        entity.setReopenNote(po.getReopenNote());
        entity.setKbIds(po.getKbIds());
        entity.setSatisfaction(po.getSatisfaction());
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

    public static FePartnerServiceTicketPO toPO(FePartnerServiceTicket entity) {
        if (entity == null) {
            return null;
        }
        FePartnerServiceTicketPO po = new FePartnerServiceTicketPO();
        po.setId(entity.getId());
        po.setTicketNo(entity.getTicketNo());
        po.setPartnerId(entity.getPartnerId());
        po.setCategory(entity.getCategory());
        po.setPriority(entity.getPriority());
        po.setTitle(entity.getTitle());
        po.setTicketDesc(entity.getDesc());
        po.setStatus(entity.getStatus());
        po.setCreatedAt(parseMinute(entity.getCreatedAt(), "创建时刻"));
        po.setAssignee(entity.getAssignee());
        po.setRespondedAt(parseMinute(entity.getRespondedAt(), "受理时刻"));
        po.setResolvedAt(parseMinute(entity.getResolvedAt(), "解决时刻"));
        po.setClosedAt(parseMinute(entity.getClosedAt(), "关闭时刻"));
        po.setResolution(entity.getResolution());
        po.setReopenNote(entity.getReopenNote());
        po.setKbIds(entity.getKbIds());
        po.setSatisfaction(entity.getSatisfaction());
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

    private static String formatMinute(LocalDateTime value) {
        return value == null ? null : value.format(MINUTE);
    }

    private static LocalDateTime parseMinute(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), MINUTE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm");
        }
    }
}