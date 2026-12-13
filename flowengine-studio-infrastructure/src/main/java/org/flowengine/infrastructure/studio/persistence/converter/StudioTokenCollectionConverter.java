package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioTokenCollectionPO;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioTokenCollection 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioTokenCollectionConverter {

    private StudioTokenCollectionConverter() {
    }

    public static StudioTokenCollection toDomain(StudioTokenCollectionPO po) {
        if (po == null) {
            return null;
        }
        StudioTokenCollection entity = new StudioTokenCollection();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setCollectionName(po.getCollectionName());
        entity.setModes(po.getModes());
        entity.setTokens(po.getTokens());
        entity.setIsReadonly(po.getIsReadonly());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioTokenCollectionPO toPO(StudioTokenCollection entity) {
        if (entity == null) {
            return null;
        }
        StudioTokenCollectionPO po = new StudioTokenCollectionPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setCollectionName(entity.getCollectionName());
        po.setModes(entity.getModes());
        po.setTokens(entity.getTokens());
        po.setIsReadonly(entity.getIsReadonly());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioTokenCollection> toDomainList(List<StudioTokenCollectionPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioTokenCollectionConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
