package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmStagePO;
import org.flowengine.pm.domain.model.entity.PmStage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmStage 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmStageConverter {

    private PmStageConverter() {
    }

    public static PmStage toDomain(PmStagePO po) {
        if (po == null) {
            return null;
        }
        PmStage entity = new PmStage();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setSortNo(po.getSortNo());
        entity.setPlannedStart(po.getPlannedStart());
        entity.setPlannedEnd(po.getPlannedEnd());
        entity.setActualStart(po.getActualStart());
        entity.setActualEnd(po.getActualEnd());
        entity.setGateChecklistJson(po.getGateChecklistJson());
        entity.setGateResult(po.getGateResult());
        entity.setGateBy(po.getGateBy());
        entity.setGateAt(po.getGateAt());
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

    public static PmStagePO toPO(PmStage entity) {
        if (entity == null) {
            return null;
        }
        PmStagePO po = new PmStagePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setSortNo(entity.getSortNo());
        po.setPlannedStart(entity.getPlannedStart());
        po.setPlannedEnd(entity.getPlannedEnd());
        po.setActualStart(entity.getActualStart());
        po.setActualEnd(entity.getActualEnd());
        po.setGateChecklistJson(entity.getGateChecklistJson());
        po.setGateResult(entity.getGateResult());
        po.setGateBy(entity.getGateBy());
        po.setGateAt(entity.getGateAt());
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

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmStage> toDomainList(List<PmStagePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmStageConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
