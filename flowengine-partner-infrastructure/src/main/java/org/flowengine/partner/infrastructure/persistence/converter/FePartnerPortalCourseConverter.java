package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalCoursePO;

/**
 * 20261116-chenweihua
 * FePartnerPortalCourse 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 课程目录无日期字段；category 中文标签、required 布尔直接映射。
 */
public final class FePartnerPortalCourseConverter {

    private FePartnerPortalCourseConverter() {
    }

    public static FePartnerPortalCourse toDomain(FePartnerPortalCoursePO po) {
        if (po == null) {
            return null;
        }
        FePartnerPortalCourse entity = new FePartnerPortalCourse();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setTitle(po.getTitle());
        entity.setCategory(po.getCategory());
        entity.setHours(po.getHours());
        entity.setRequired(po.getRequired());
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

    public static FePartnerPortalCoursePO toPO(FePartnerPortalCourse entity) {
        if (entity == null) {
            return null;
        }
        FePartnerPortalCoursePO po = new FePartnerPortalCoursePO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setTitle(entity.getTitle());
        po.setCategory(entity.getCategory());
        po.setHours(entity.getHours());
        po.setRequired(entity.getRequired());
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
}
