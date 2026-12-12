package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.core.entity.HrHeadcountLog;
import org.flowengine.infrastructure.hr.persistence.HrHeadcountLogPO;

/**
 * HrHeadcountLog 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrHeadcountLogConverter {

    private HrHeadcountLogConverter() {
    }

    public static HrHeadcountLog toDomain(HrHeadcountLogPO po) {
        if (po == null) {
            return null;
        }
        HrHeadcountLog entity = new HrHeadcountLog();
        entity.setId(po.getId());
        entity.setHeadcountId(po.getHeadcountId());
        entity.setDeptId(po.getDeptId());
        entity.setPostId(po.getPostId());
        entity.setYear(po.getYear());
        entity.setBeforeCount(po.getBeforeCount());
        entity.setAfterCount(po.getAfterCount());
        entity.setReason(po.getReason());
        entity.setOperator(po.getOperator());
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

    public static HrHeadcountLogPO toPO(HrHeadcountLog entity) {
        if (entity == null) {
            return null;
        }
        HrHeadcountLogPO po = new HrHeadcountLogPO();
        po.setId(entity.getId());
        po.setHeadcountId(entity.getHeadcountId());
        po.setDeptId(entity.getDeptId());
        po.setPostId(entity.getPostId());
        po.setYear(entity.getYear());
        po.setBeforeCount(entity.getBeforeCount());
        po.setAfterCount(entity.getAfterCount());
        po.setReason(entity.getReason());
        po.setOperator(entity.getOperator());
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
