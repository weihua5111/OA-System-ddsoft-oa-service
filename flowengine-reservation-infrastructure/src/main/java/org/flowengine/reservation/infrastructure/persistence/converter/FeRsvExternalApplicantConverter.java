package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvExternalApplicant;
import org.flowengine.reservation.infrastructure.persistence.FeRsvExternalApplicantPO;

/**
 * 20261009-chenweihua
 * FeRsvExternalApplicant 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvExternalApplicantConverter {

    private FeRsvExternalApplicantConverter() {
    }

    public static FeRsvExternalApplicant toDomain(FeRsvExternalApplicantPO po) {
        if (po == null) {
            return null;
        }
        FeRsvExternalApplicant entity = new FeRsvExternalApplicant();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setMobile(po.getMobile());
        entity.setIdType(po.getIdType());
        entity.setIdNo(po.getIdNo());
        entity.setCompany(po.getCompany());
        entity.setSource(po.getSource());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvExternalApplicantPO toPO(FeRsvExternalApplicant entity) {
        if (entity == null) {
            return null;
        }
        FeRsvExternalApplicantPO po = new FeRsvExternalApplicantPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setMobile(entity.getMobile());
        po.setIdType(entity.getIdType());
        po.setIdNo(entity.getIdNo());
        po.setCompany(entity.getCompany());
        po.setSource(entity.getSource());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
