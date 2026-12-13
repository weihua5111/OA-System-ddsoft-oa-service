package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmMilestonePO;
import org.flowengine.pm.domain.model.entity.PmMilestone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmMilestone 领域实体 ↔ 持久化对象转换器（M4 pm P3：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmMilestoneConverter {

    private PmMilestoneConverter() {
    }

    public static PmMilestone toDomain(PmMilestonePO po) {
        if (po == null) {
            return null;
        }
        PmMilestone entity = new PmMilestone();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setPlannedDate(po.getPlannedDate());
        entity.setActualDate(po.getActualDate());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeliverable(po.getDeliverable());
        entity.setAcceptorId(po.getAcceptorId());
        entity.setAcceptorName(po.getAcceptorName());
        entity.setAcceptanceStatus(po.getAcceptanceStatus());
        entity.setTaskId(po.getTaskId());
        entity.setDescription(po.getDescription());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmMilestonePO toPO(PmMilestone entity) {
        if (entity == null) {
            return null;
        }
        PmMilestonePO po = new PmMilestonePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setPlannedDate(entity.getPlannedDate());
        po.setActualDate(entity.getActualDate());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeliverable(entity.getDeliverable());
        po.setAcceptorId(entity.getAcceptorId());
        po.setAcceptorName(entity.getAcceptorName());
        po.setAcceptanceStatus(entity.getAcceptanceStatus());
        po.setTaskId(entity.getTaskId());
        po.setDescription(entity.getDescription());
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
    public static List<PmMilestone> toDomainList(List<PmMilestonePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmMilestoneConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
