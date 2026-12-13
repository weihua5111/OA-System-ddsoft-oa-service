package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmIterationPO;
import org.flowengine.pm.domain.model.entity.PmIteration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmIteration 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmIterationConverter {

    private PmIterationConverter() {
    }

    public static PmIteration toDomain(PmIterationPO po) {
        if (po == null) {
            return null;
        }
        PmIteration entity = new PmIteration();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setGoal(po.getGoal());
        entity.setStartDate(po.getStartDate());
        entity.setEndDate(po.getEndDate());
        entity.setCapacityPoints(po.getCapacityPoints());
        entity.setCapacityHours(po.getCapacityHours());
        entity.setStatus(po.getStatus());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmIterationPO toPO(PmIteration entity) {
        if (entity == null) {
            return null;
        }
        PmIterationPO po = new PmIterationPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setGoal(entity.getGoal());
        po.setStartDate(entity.getStartDate());
        po.setEndDate(entity.getEndDate());
        po.setCapacityPoints(entity.getCapacityPoints());
        po.setCapacityHours(entity.getCapacityHours());
        po.setStatus(entity.getStatus());
        po.setVersion(entity.getVersion());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmIteration> toDomainList(List<PmIterationPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmIterationConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
