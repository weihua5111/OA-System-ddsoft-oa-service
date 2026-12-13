package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioProjectPreferencePO;
import org.flowengine.studio.domain.model.entity.StudioProjectPreference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioProjectPreference 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioProjectPreferenceConverter {

    private StudioProjectPreferenceConverter() {
    }

    public static StudioProjectPreference toDomain(StudioProjectPreferencePO po) {
        if (po == null) {
            return null;
        }
        StudioProjectPreference entity = new StudioProjectPreference();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPreferenceKey(po.getPreferenceKey());
        entity.setPreferenceValue(po.getPreferenceValue());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioProjectPreferencePO toPO(StudioProjectPreference entity) {
        if (entity == null) {
            return null;
        }
        StudioProjectPreferencePO po = new StudioProjectPreferencePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPreferenceKey(entity.getPreferenceKey());
        po.setPreferenceValue(entity.getPreferenceValue());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioProjectPreference> toDomainList(List<StudioProjectPreferencePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioProjectPreferenceConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
