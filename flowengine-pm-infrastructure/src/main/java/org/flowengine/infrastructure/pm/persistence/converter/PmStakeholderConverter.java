package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmStakeholderPO;
import org.flowengine.pm.domain.model.entity.PmStakeholder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmStakeholder 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmStakeholderConverter {

    private PmStakeholderConverter() {
    }

    public static PmStakeholder toDomain(PmStakeholderPO po) {
        if (po == null) {
            return null;
        }
        PmStakeholder entity = new PmStakeholder();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setDept(po.getDept());
        entity.setRole(po.getRole());
        entity.setInfluence(po.getInfluence());
        entity.setInterest(po.getInterest());
        entity.setStrategy(po.getStrategy());
        entity.setExpectation(po.getExpectation());
        entity.setUserId(po.getUserId());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmStakeholderPO toPO(PmStakeholder entity) {
        if (entity == null) {
            return null;
        }
        PmStakeholderPO po = new PmStakeholderPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setDept(entity.getDept());
        po.setRole(entity.getRole());
        po.setInfluence(entity.getInfluence());
        po.setInterest(entity.getInterest());
        po.setStrategy(entity.getStrategy());
        po.setExpectation(entity.getExpectation());
        po.setUserId(entity.getUserId());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmStakeholder> toDomainList(List<PmStakeholderPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmStakeholderConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
