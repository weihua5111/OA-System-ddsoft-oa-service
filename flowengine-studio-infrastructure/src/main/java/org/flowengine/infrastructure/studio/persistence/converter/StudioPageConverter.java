package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioPagePO;
import org.flowengine.studio.domain.model.entity.StudioPage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioPage 领域实体 ↔ 持久化对象转换器（M4 studio B3 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioPageConverter {

    private StudioPageConverter() {
    }

    public static StudioPage toDomain(StudioPagePO po) {
        if (po == null) {
            return null;
        }
        StudioPage entity = new StudioPage();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setCanvasId(po.getCanvasId());
        entity.setPageName(po.getPageName());
        entity.setSortOrder(po.getSortOrder());
        entity.setWidth(po.getWidth());
        entity.setHeight(po.getHeight());
        entity.setBackground(po.getBackground());
        entity.setContent(po.getContent());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDeletedAt(po.getDeletedAt());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioPagePO toPO(StudioPage entity) {
        if (entity == null) {
            return null;
        }
        StudioPagePO po = new StudioPagePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setCanvasId(entity.getCanvasId());
        po.setPageName(entity.getPageName());
        po.setSortOrder(entity.getSortOrder());
        po.setWidth(entity.getWidth());
        po.setHeight(entity.getHeight());
        po.setBackground(entity.getBackground());
        po.setContent(entity.getContent());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDeletedAt(entity.getDeletedAt());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioPage> toDomainList(List<StudioPagePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioPageConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
