package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.infrastructure.hr.persistence.HrCoursePO;

/**
 * HrCourse 领域实体 ↔ 持久化对象转换器（M4 H2，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrCourseConverter {

    private HrCourseConverter() {
    }

    public static HrCourse toDomain(HrCoursePO po) {
        if (po == null) {
            return null;
        }
        HrCourse entity = new HrCourse();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setCategory(po.getCategory());
        entity.setLecturer(po.getLecturer());
        entity.setHours(po.getHours());
        entity.setCredits(po.getCredits());
        entity.setDescription(po.getDescription());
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

    public static HrCoursePO toPO(HrCourse entity) {
        if (entity == null) {
            return null;
        }
        HrCoursePO po = new HrCoursePO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setCategory(entity.getCategory());
        po.setLecturer(entity.getLecturer());
        po.setHours(entity.getHours());
        po.setCredits(entity.getCredits());
        po.setDescription(entity.getDescription());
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
