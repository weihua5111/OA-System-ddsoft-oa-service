package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmChangePO;
import org.flowengine.pm.domain.model.entity.PmChange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmChange 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmChangeConverter {

    private PmChangeConverter() {
    }

    public static PmChange toDomain(PmChangePO po) {
        if (po == null) {
            return null;
        }
        PmChange entity = new PmChange();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setChangeCode(po.getChangeCode());
        entity.setTitle(po.getTitle());
        entity.setSource(po.getSource());
        entity.setDescription(po.getDescription());
        entity.setReason(po.getReason());
        entity.setImpactScope(po.getImpactScope());
        entity.setImpactDays(po.getImpactDays());
        entity.setImpactCost(po.getImpactCost());
        entity.setImpactResource(po.getImpactResource());
        entity.setImpactRisk(po.getImpactRisk());
        entity.setStatus(po.getStatus());
        entity.setDecidedId(po.getDecidedId());
        entity.setDecidedName(po.getDecidedName());
        entity.setDecidedAt(po.getDecidedAt());
        entity.setDecisionNote(po.getDecisionNote());
        entity.setImplementTaskId(po.getImplementTaskId());
        entity.setBaselineId(po.getBaselineId());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmChangePO toPO(PmChange entity) {
        if (entity == null) {
            return null;
        }
        PmChangePO po = new PmChangePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setChangeCode(entity.getChangeCode());
        po.setTitle(entity.getTitle());
        po.setSource(entity.getSource());
        po.setDescription(entity.getDescription());
        po.setReason(entity.getReason());
        po.setImpactScope(entity.getImpactScope());
        po.setImpactDays(entity.getImpactDays());
        po.setImpactCost(entity.getImpactCost());
        po.setImpactResource(entity.getImpactResource());
        po.setImpactRisk(entity.getImpactRisk());
        po.setStatus(entity.getStatus());
        po.setDecidedId(entity.getDecidedId());
        po.setDecidedName(entity.getDecidedName());
        po.setDecidedAt(entity.getDecidedAt());
        po.setDecisionNote(entity.getDecisionNote());
        po.setImplementTaskId(entity.getImplementTaskId());
        po.setBaselineId(entity.getBaselineId());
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
    public static List<PmChange> toDomainList(List<PmChangePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmChangeConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
