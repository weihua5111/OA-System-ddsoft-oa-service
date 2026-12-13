package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmRiskPO;
import org.flowengine.pm.domain.model.entity.PmRisk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmRisk 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmRiskConverter {

    private PmRiskConverter() {
    }

    public static PmRisk toDomain(PmRiskPO po) {
        if (po == null) {
            return null;
        }
        PmRisk entity = new PmRisk();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setRiskCode(po.getRiskCode());
        entity.setDescription(po.getDescription());
        entity.setCategory(po.getCategory());
        entity.setProbability(po.getProbability());
        entity.setImpact(po.getImpact());
        entity.setScore(po.getScore());
        entity.setLevel(po.getLevel());
        entity.setStrategy(po.getStrategy());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setTriggerCondition(po.getTriggerCondition());
        entity.setResponseTaskId(po.getResponseTaskId());
        entity.setStatus(po.getStatus());
        entity.setIssueId(po.getIssueId());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmRiskPO toPO(PmRisk entity) {
        if (entity == null) {
            return null;
        }
        PmRiskPO po = new PmRiskPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setRiskCode(entity.getRiskCode());
        po.setDescription(entity.getDescription());
        po.setCategory(entity.getCategory());
        po.setProbability(entity.getProbability());
        po.setImpact(entity.getImpact());
        po.setScore(entity.getScore());
        po.setLevel(entity.getLevel());
        po.setStrategy(entity.getStrategy());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setTriggerCondition(entity.getTriggerCondition());
        po.setResponseTaskId(entity.getResponseTaskId());
        po.setStatus(entity.getStatus());
        po.setIssueId(entity.getIssueId());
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
    public static List<PmRisk> toDomainList(List<PmRiskPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmRiskConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
