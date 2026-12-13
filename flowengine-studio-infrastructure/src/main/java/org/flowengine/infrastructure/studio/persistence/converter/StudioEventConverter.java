package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioEventPO;
import org.flowengine.studio.domain.model.entity.StudioEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioEvent 领域实体 ↔ 持久化对象转换器（M4 studio B3 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioEventConverter {

    private StudioEventConverter() {
    }

    public static StudioEvent toDomain(StudioEventPO po) {
        if (po == null) {
            return null;
        }
        StudioEvent entity = new StudioEvent();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPageId(po.getPageId());
        entity.setNodeId(po.getNodeId());
        entity.setScope(po.getScope());
        entity.setTrigger(po.getTrigger());
        entity.setTriggerParam(po.getTriggerParam());
        entity.setActions(po.getActions());
        entity.setSortNo(po.getSortNo());
        entity.setEnabled(po.getEnabled());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTempId(po.getTempId());
        return entity;
    }

    public static StudioEventPO toPO(StudioEvent entity) {
        if (entity == null) {
            return null;
        }
        StudioEventPO po = new StudioEventPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPageId(entity.getPageId());
        po.setNodeId(entity.getNodeId());
        po.setScope(entity.getScope());
        po.setTrigger(entity.getTrigger());
        po.setTriggerParam(entity.getTriggerParam());
        po.setActions(entity.getActions());
        po.setSortNo(entity.getSortNo());
        po.setEnabled(entity.getEnabled());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTempId(entity.getTempId());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioEvent> toDomainList(List<StudioEventPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioEventConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
