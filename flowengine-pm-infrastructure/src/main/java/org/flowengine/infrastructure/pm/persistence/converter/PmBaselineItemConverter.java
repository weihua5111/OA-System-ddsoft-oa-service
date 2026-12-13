package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmBaselineItemPO;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmBaselineItem 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmBaselineItemConverter {

    private PmBaselineItemConverter() {
    }

    public static PmBaselineItem toDomain(PmBaselineItemPO po) {
        if (po == null) {
            return null;
        }
        PmBaselineItem entity = new PmBaselineItem();
        entity.setId(po.getId());
        entity.setBaselineId(po.getBaselineId());
        entity.setProjectId(po.getProjectId());
        entity.setObjectType(po.getObjectType());
        entity.setObjectId(po.getObjectId());
        entity.setPlannedStart(po.getPlannedStart());
        entity.setPlannedEnd(po.getPlannedEnd());
        entity.setDurationDays(po.getDurationDays());
        entity.setEstimatedHours(po.getEstimatedHours());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmBaselineItemPO toPO(PmBaselineItem entity) {
        if (entity == null) {
            return null;
        }
        PmBaselineItemPO po = new PmBaselineItemPO();
        po.setId(entity.getId());
        po.setBaselineId(entity.getBaselineId());
        po.setProjectId(entity.getProjectId());
        po.setObjectType(entity.getObjectType());
        po.setObjectId(entity.getObjectId());
        po.setPlannedStart(entity.getPlannedStart());
        po.setPlannedEnd(entity.getPlannedEnd());
        po.setDurationDays(entity.getDurationDays());
        po.setEstimatedHours(entity.getEstimatedHours());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmBaselineItem> toDomainList(List<PmBaselineItemPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmBaselineItemConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
