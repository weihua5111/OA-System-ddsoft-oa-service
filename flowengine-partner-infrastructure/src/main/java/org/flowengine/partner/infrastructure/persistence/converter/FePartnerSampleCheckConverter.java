package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.infrastructure.persistence.FePartnerSampleCheckPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * FePartnerSampleCheck 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 */
public final class FePartnerSampleCheckConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerSampleCheckConverter() {
    }

    public static FePartnerSampleCheck toDomain(FePartnerSampleCheckPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSampleCheck entity = new FePartnerSampleCheck();
        entity.setId(po.getId());
        entity.setSampleNo(po.getSampleNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setName(po.getName());
        entity.setCategory(po.getCategory());
        entity.setSpec(po.getSpec());
        entity.setQuantity(po.getQuantity());
        entity.setProcessNote(po.getProcessNote());
        entity.setSubmittedBy(po.getSubmittedBy());
        entity.setSubmittedAt(formatDate(po.getSubmittedAt()));
        entity.setRound(po.getRound());
        entity.setPrevId(po.getPrevId());
        entity.setStatus(po.getStatus());
        entity.setInspector(po.getInspector());
        entity.setStartedAt(formatDate(po.getStartedAt()));
        entity.setConcludedAt(formatDate(po.getConcludedAt()));
        entity.setReportUrl(po.getReportUrl());
        entity.setFailReason(po.getFailReason());
        entity.setScore(po.getScore());
        entity.setNote(po.getNote());
        entity.setCancelOperator(po.getCancelOperator());
        entity.setCancelledAt(formatDate(po.getCancelledAt()));
        entity.setCancelReason(po.getCancelReason());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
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

    public static FePartnerSampleCheckPO toPO(FePartnerSampleCheck entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSampleCheckPO po = new FePartnerSampleCheckPO();
        po.setId(entity.getId());
        po.setSampleNo(entity.getSampleNo());
        po.setPartnerId(entity.getPartnerId());
        po.setName(entity.getName());
        po.setCategory(entity.getCategory());
        po.setSpec(entity.getSpec());
        po.setQuantity(entity.getQuantity());
        po.setProcessNote(entity.getProcessNote());
        po.setSubmittedBy(entity.getSubmittedBy());
        po.setSubmittedAt(parseDate(entity.getSubmittedAt(), "送检日期"));
        po.setRound(entity.getRound());
        po.setPrevId(entity.getPrevId());
        po.setStatus(entity.getStatus());
        po.setInspector(entity.getInspector());
        po.setStartedAt(parseDate(entity.getStartedAt(), "启动验收日期"));
        po.setConcludedAt(parseDate(entity.getConcludedAt(), "出结论日期"));
        po.setReportUrl(entity.getReportUrl());
        po.setFailReason(entity.getFailReason());
        po.setScore(entity.getScore());
        po.setNote(entity.getNote());
        po.setCancelOperator(entity.getCancelOperator());
        po.setCancelledAt(parseDate(entity.getCancelledAt(), "取消日期"));
        po.setCancelReason(entity.getCancelReason());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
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