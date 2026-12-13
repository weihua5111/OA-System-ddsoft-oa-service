package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioComponentPO;
import org.flowengine.studio.domain.model.entity.StudioComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioComponent 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioComponentConverter {

    private StudioComponentConverter() {
    }

    public static StudioComponent toDomain(StudioComponentPO po) {
        if (po == null) {
            return null;
        }
        StudioComponent entity = new StudioComponent();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setSetId(po.getSetId());
        entity.setComponentName(po.getComponentName());
        entity.setMainNodeId(po.getMainNodeId());
        entity.setVariantValues(po.getVariantValues());
        entity.setPropDefs(po.getPropDefs());
        entity.setDescription(po.getDescription());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioComponentPO toPO(StudioComponent entity) {
        if (entity == null) {
            return null;
        }
        StudioComponentPO po = new StudioComponentPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setSetId(entity.getSetId());
        po.setComponentName(entity.getComponentName());
        po.setMainNodeId(entity.getMainNodeId());
        po.setVariantValues(entity.getVariantValues());
        po.setPropDefs(entity.getPropDefs());
        po.setDescription(entity.getDescription());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioComponent> toDomainList(List<StudioComponentPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioComponentConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
