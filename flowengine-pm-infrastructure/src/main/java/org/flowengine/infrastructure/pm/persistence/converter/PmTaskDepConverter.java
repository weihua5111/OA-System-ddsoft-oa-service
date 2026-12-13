package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmTaskDepPO;
import org.flowengine.pm.domain.model.entity.PmTaskDep;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmTaskDep 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmTaskDepConverter {

    private PmTaskDepConverter() {
    }

    public static PmTaskDep toDomain(PmTaskDepPO po) {
        if (po == null) {
            return null;
        }
        PmTaskDep entity = new PmTaskDep();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPredId(po.getPredId());
        entity.setSuccId(po.getSuccId());
        entity.setDepType(po.getDepType());
        entity.setLagDays(po.getLagDays());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmTaskDepPO toPO(PmTaskDep entity) {
        if (entity == null) {
            return null;
        }
        PmTaskDepPO po = new PmTaskDepPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPredId(entity.getPredId());
        po.setSuccId(entity.getSuccId());
        po.setDepType(entity.getDepType());
        po.setLagDays(entity.getLagDays());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmTaskDep> toDomainList(List<PmTaskDepPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmTaskDepConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
