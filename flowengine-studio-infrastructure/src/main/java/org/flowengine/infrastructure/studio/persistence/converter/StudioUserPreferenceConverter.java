package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioUserPreferencePO;
import org.flowengine.studio.domain.model.entity.StudioUserPreference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioUserPreference 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioUserPreferenceConverter {

    private StudioUserPreferenceConverter() {
    }

    public static StudioUserPreference toDomain(StudioUserPreferencePO po) {
        if (po == null) {
            return null;
        }
        StudioUserPreference entity = new StudioUserPreference();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setPreferenceKey(po.getPreferenceKey());
        entity.setPreferenceValue(po.getPreferenceValue());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioUserPreferencePO toPO(StudioUserPreference entity) {
        if (entity == null) {
            return null;
        }
        StudioUserPreferencePO po = new StudioUserPreferencePO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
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
    public static List<StudioUserPreference> toDomainList(List<StudioUserPreferencePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioUserPreferenceConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
