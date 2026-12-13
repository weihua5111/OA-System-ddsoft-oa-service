package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioVersionPO;
import org.flowengine.studio.domain.model.entity.StudioVersion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioVersion 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioVersionConverter {

    private StudioVersionConverter() {
    }

    public static StudioVersion toDomain(StudioVersionPO po) {
        if (po == null) {
            return null;
        }
        StudioVersion entity = new StudioVersion();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPageId(po.getPageId());
        entity.setVersionLabel(po.getVersionLabel());
        entity.setSnapshot(po.getSnapshot());
        entity.setNodeCount(po.getNodeCount());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioVersionPO toPO(StudioVersion entity) {
        if (entity == null) {
            return null;
        }
        StudioVersionPO po = new StudioVersionPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPageId(entity.getPageId());
        po.setVersionLabel(entity.getVersionLabel());
        po.setSnapshot(entity.getSnapshot());
        po.setNodeCount(entity.getNodeCount());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioVersion> toDomainList(List<StudioVersionPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioVersionConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
