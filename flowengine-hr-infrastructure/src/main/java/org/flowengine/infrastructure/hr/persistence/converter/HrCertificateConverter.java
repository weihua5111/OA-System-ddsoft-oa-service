package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.infrastructure.hr.persistence.HrCertificatePO;

/**
 * HrCertificate 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrCertificateConverter {

    private HrCertificateConverter() {
    }

    public static HrCertificate toDomain(HrCertificatePO po) {
        if (po == null) {
            return null;
        }
        HrCertificate entity = new HrCertificate();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setType(po.getType());
        entity.setCertNo(po.getCertNo());
        entity.setIssuer(po.getIssuer());
        entity.setIssueDate(po.getIssueDate());
        entity.setExpireDate(po.getExpireDate());
        entity.setAttachments(po.getAttachments());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static HrCertificatePO toPO(HrCertificate entity) {
        if (entity == null) {
            return null;
        }
        HrCertificatePO po = new HrCertificatePO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setType(entity.getType());
        po.setCertNo(entity.getCertNo());
        po.setIssuer(entity.getIssuer());
        po.setIssueDate(entity.getIssueDate());
        po.setExpireDate(entity.getExpireDate());
        po.setAttachments(entity.getAttachments());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
