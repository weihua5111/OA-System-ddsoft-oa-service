package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.infrastructure.persistence.FePartnerQualificationPO;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 20261115-chenweihua
 * FePartnerQualification 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 日期口径在边界显式转换：契约 yyyy-MM-dd，实体 String 承接，PO LocalDate 落库；
 * 格式非法在这里报中文业务异常，不让 DateTimeParseException 泄漏成 500。
 */
public final class FePartnerQualificationConverter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private FePartnerQualificationConverter() {
    }

    public static FePartnerQualification toDomain(FePartnerQualificationPO po) {
        if (po == null) {
            return null;
        }
        FePartnerQualification entity = new FePartnerQualification();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setQualType(po.getQualType());
        entity.setQualName(po.getQualName());
        entity.setCertNo(po.getCertNo());
        entity.setIssueOrg(po.getIssueOrg());
        entity.setIssueDate(po.getIssueDate() == null ? null : po.getIssueDate().format(DATE));
        entity.setExpireDate(po.getExpireDate() == null ? null : po.getExpireDate().format(DATE));
        entity.setStatus(po.getStatus());
        entity.setFileName(po.getFileName());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerQualificationPO toPO(FePartnerQualification entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQualificationPO po = new FePartnerQualificationPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setQualType(entity.getQualType());
        po.setQualName(entity.getQualName());
        po.setCertNo(entity.getCertNo());
        po.setIssueOrg(entity.getIssueOrg());
        po.setIssueDate(parseDate(entity.getIssueDate(), "发证日期"));
        po.setExpireDate(parseDate(entity.getExpireDate(), "到期日期"));
        po.setStatus(entity.getStatus());
        po.setFileName(entity.getFileName());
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
