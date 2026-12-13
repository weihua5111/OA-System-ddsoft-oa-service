package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioProjectPO;
import org.flowengine.studio.domain.model.entity.StudioProject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioProject 领域实体 ↔ 持久化对象转换器（M4 studio B3 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioProjectConverter {

    private StudioProjectConverter() {
    }

    public static StudioProject toDomain(StudioProjectPO po) {
        if (po == null) {
            return null;
        }
        StudioProject entity = new StudioProject();
        entity.setId(po.getId());
        entity.setProjectName(po.getProjectName());
        entity.setProjectType(po.getProjectType());
        entity.setDescription(po.getDescription());
        entity.setCanvasWidth(po.getCanvasWidth());
        entity.setCanvasHeight(po.getCanvasHeight());
        entity.setCoverUrl(po.getCoverUrl());
        entity.setStarred(po.getStarred());
        entity.setStatus(po.getStatus());
        entity.setRevision(po.getRevision());
        entity.setLibraryJson(po.getLibraryJson());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setPageCount(po.getPageCount());
        return entity;
    }

    public static StudioProjectPO toPO(StudioProject entity) {
        if (entity == null) {
            return null;
        }
        StudioProjectPO po = new StudioProjectPO();
        po.setId(entity.getId());
        po.setProjectName(entity.getProjectName());
        po.setProjectType(entity.getProjectType());
        po.setDescription(entity.getDescription());
        po.setCanvasWidth(entity.getCanvasWidth());
        po.setCanvasHeight(entity.getCanvasHeight());
        po.setCoverUrl(entity.getCoverUrl());
        po.setStarred(entity.getStarred());
        po.setStatus(entity.getStatus());
        po.setRevision(entity.getRevision());
        po.setLibraryJson(entity.getLibraryJson());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setPageCount(entity.getPageCount());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioProject> toDomainList(List<StudioProjectPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioProjectConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
