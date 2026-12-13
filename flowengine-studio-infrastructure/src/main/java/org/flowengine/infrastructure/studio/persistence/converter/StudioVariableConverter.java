package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioVariablePO;
import org.flowengine.studio.domain.model.entity.StudioVariable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioVariable 领域实体 ↔ 持久化对象转换器（M4 studio B3 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioVariableConverter {

    private StudioVariableConverter() {
    }

    public static StudioVariable toDomain(StudioVariablePO po) {
        if (po == null) {
            return null;
        }
        StudioVariable entity = new StudioVariable();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setPageId(po.getPageId());
        entity.setScope(po.getScope());
        entity.setName(po.getName());
        entity.setValue(po.getValue());
        entity.setValueType(po.getValueType());
        entity.setSortNo(po.getSortNo());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTempId(po.getTempId());
        return entity;
    }

    public static StudioVariablePO toPO(StudioVariable entity) {
        if (entity == null) {
            return null;
        }
        StudioVariablePO po = new StudioVariablePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setPageId(entity.getPageId());
        po.setScope(entity.getScope());
        po.setName(entity.getName());
        po.setValue(entity.getValue());
        po.setValueType(entity.getValueType());
        po.setSortNo(entity.getSortNo());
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
    public static List<StudioVariable> toDomainList(List<StudioVariablePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioVariableConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
