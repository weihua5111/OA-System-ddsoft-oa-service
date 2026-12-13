package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioCanvasPO;
import org.flowengine.studio.domain.model.entity.StudioCanvas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioCanvas 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioCanvasConverter {

    private StudioCanvasConverter() {
    }

    public static StudioCanvas toDomain(StudioCanvasPO po) {
        if (po == null) {
            return null;
        }
        StudioCanvas entity = new StudioCanvas();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setCanvasName(po.getCanvasName());
        entity.setSortOrder(po.getSortOrder());
        entity.setFolderId(po.getFolderId());
        entity.setWidth(po.getWidth());
        entity.setHeight(po.getHeight());
        entity.setBackground(po.getBackground());
        entity.setDeletedAt(po.getDeletedAt());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioCanvasPO toPO(StudioCanvas entity) {
        if (entity == null) {
            return null;
        }
        StudioCanvasPO po = new StudioCanvasPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setCanvasName(entity.getCanvasName());
        po.setSortOrder(entity.getSortOrder());
        po.setFolderId(entity.getFolderId());
        po.setWidth(entity.getWidth());
        po.setHeight(entity.getHeight());
        po.setBackground(entity.getBackground());
        po.setDeletedAt(entity.getDeletedAt());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioCanvas> toDomainList(List<StudioCanvasPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioCanvasConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
