package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioComponentSetPO;
import org.flowengine.studio.domain.model.entity.StudioComponentSet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioComponentSet 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioComponentSetConverter {

    private StudioComponentSetConverter() {
    }

    public static StudioComponentSet toDomain(StudioComponentSetPO po) {
        if (po == null) {
            return null;
        }
        StudioComponentSet entity = new StudioComponentSet();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setSetName(po.getSetName());
        entity.setVariantAxes(po.getVariantAxes());
        entity.setLayout(po.getLayout());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioComponentSetPO toPO(StudioComponentSet entity) {
        if (entity == null) {
            return null;
        }
        StudioComponentSetPO po = new StudioComponentSetPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setSetName(entity.getSetName());
        po.setVariantAxes(entity.getVariantAxes());
        po.setLayout(entity.getLayout());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioComponentSet> toDomainList(List<StudioComponentSetPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioComponentSetConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
