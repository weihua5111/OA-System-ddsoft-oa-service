package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerGradeLog;
import org.flowengine.partner.infrastructure.persistence.FePartnerGradeLogPO;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261116-chenweihua
 * FePartnerGradeLog 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 时间戳口径在边界显式转换：契约 yyyy-MM-dd HH:mm:ss，实体 String 承接，PO LocalDateTime 落库；
 * createTime（调级时间）格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerGradeLogConverter {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private FePartnerGradeLogConverter() {
    }

    public static FePartnerGradeLog toDomain(FePartnerGradeLogPO po) {
        if (po == null) {
            return null;
        }
        FePartnerGradeLog entity = new FePartnerGradeLog();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setRoleId(po.getRoleId());
        entity.setOldGrade(po.getOldGrade());
        entity.setNewGrade(po.getNewGrade());
        entity.setReason(po.getReason());
        entity.setCreateTime(po.getCreateTime() == null ? null : po.getCreateTime().format(DATETIME));
        entity.setVersion(po.getVersion());
        entity.setProcessInstId(po.getProcessInstId());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerGradeLogPO toPO(FePartnerGradeLog entity) {
        if (entity == null) {
            return null;
        }
        FePartnerGradeLogPO po = new FePartnerGradeLogPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setRoleId(entity.getRoleId());
        po.setOldGrade(entity.getOldGrade());
        po.setNewGrade(entity.getNewGrade());
        po.setReason(entity.getReason());
        po.setCreateTime(parseDateTime(entity.getCreateTime()));
        po.setVersion(entity.getVersion());
        po.setProcessInstId(entity.getProcessInstId());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException("调级时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}
