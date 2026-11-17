package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.infrastructure.persistence.FePartnerExitCasePO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerExitCase 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 各日期契约 yyyy-MM-dd（demo 日期粒度），实体 String 承接，PO LocalDate 落库。
 */
public final class FePartnerExitCaseConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerExitCaseConverter() {
    }

    public static FePartnerExitCase toDomain(FePartnerExitCasePO po) {
        if (po == null) {
            return null;
        }
        FePartnerExitCase entity = new FePartnerExitCase();
        entity.setId(po.getId());
        entity.setExitNo(po.getExitNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setType(po.getType());
        entity.setReason(po.getReason());
        entity.setStatus(po.getStatus());
        entity.setInitiator(po.getInitiator());
        entity.setInitiatedAt(formatDate(po.getInitiatedAt()));
        entity.setRetainStrategy(po.getRetainStrategy());
        entity.setApprover(po.getApprover());
        entity.setApprovedAt(formatDate(po.getApprovedAt()));
        entity.setOpinion(po.getOpinion());
        entity.setStartedAt(formatDate(po.getStartedAt()));
        entity.setCompletedAt(formatDate(po.getCompletedAt()));
        entity.setCompleteNote(po.getCompleteNote());
        entity.setCancelledAt(formatDate(po.getCancelledAt()));
        entity.setCancelOperator(po.getCancelOperator());
        entity.setCancelReason(po.getCancelReason());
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

    public static FePartnerExitCasePO toPO(FePartnerExitCase entity) {
        if (entity == null) {
            return null;
        }
        FePartnerExitCasePO po = new FePartnerExitCasePO();
        po.setId(entity.getId());
        po.setExitNo(entity.getExitNo());
        po.setPartnerId(entity.getPartnerId());
        po.setType(entity.getType());
        po.setReason(entity.getReason());
        po.setStatus(entity.getStatus());
        po.setInitiator(entity.getInitiator());
        po.setInitiatedAt(parseDate(entity.getInitiatedAt(), "发起日期"));
        po.setRetainStrategy(entity.getRetainStrategy());
        po.setApprover(entity.getApprover());
        po.setApprovedAt(parseDate(entity.getApprovedAt(), "批准日期"));
        po.setOpinion(entity.getOpinion());
        po.setStartedAt(parseDate(entity.getStartedAt(), "启动执行日期"));
        po.setCompletedAt(parseDate(entity.getCompletedAt(), "完成退出日期"));
        po.setCompleteNote(entity.getCompleteNote());
        po.setCancelledAt(parseDate(entity.getCancelledAt(), "取消日期"));
        po.setCancelOperator(entity.getCancelOperator());
        po.setCancelReason(entity.getCancelReason());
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