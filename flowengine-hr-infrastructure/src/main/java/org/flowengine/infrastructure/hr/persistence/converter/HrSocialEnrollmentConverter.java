package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.infrastructure.hr.persistence.HrSocialEnrollmentPO;

/**
 * HrSocialEnrollment 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrSocialEnrollmentConverter {

    private HrSocialEnrollmentConverter() {
    }

    public static HrSocialEnrollment toDomain(HrSocialEnrollmentPO po) {
        if (po == null) {
            return null;
        }
        HrSocialEnrollment entity = new HrSocialEnrollment();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setSchemeId(po.getSchemeId());
        entity.setBase(po.getBase());
        entity.setStartMonth(po.getStartMonth());
        entity.setEndMonth(po.getEndMonth());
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

    public static HrSocialEnrollmentPO toPO(HrSocialEnrollment entity) {
        if (entity == null) {
            return null;
        }
        HrSocialEnrollmentPO po = new HrSocialEnrollmentPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setSchemeId(entity.getSchemeId());
        po.setBase(entity.getBase());
        po.setStartMonth(entity.getStartMonth());
        po.setEndMonth(entity.getEndMonth());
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
