package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAssetPO;
import org.flowengine.studio.domain.model.entity.StudioAsset;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioAsset 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioAssetConverter {

    private StudioAssetConverter() {
    }

    public static StudioAsset toDomain(StudioAssetPO po) {
        if (po == null) {
            return null;
        }
        StudioAsset entity = new StudioAsset();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setAssetName(po.getAssetName());
        entity.setAssetType(po.getAssetType());
        entity.setFileUrl(po.getFileUrl());
        entity.setFileSize(po.getFileSize());
        entity.setMimeType(po.getMimeType());
        entity.setWidth(po.getWidth());
        entity.setHeight(po.getHeight());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioAssetPO toPO(StudioAsset entity) {
        if (entity == null) {
            return null;
        }
        StudioAssetPO po = new StudioAssetPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setAssetName(entity.getAssetName());
        po.setAssetType(entity.getAssetType());
        po.setFileUrl(entity.getFileUrl());
        po.setFileSize(entity.getFileSize());
        po.setMimeType(entity.getMimeType());
        po.setWidth(entity.getWidth());
        po.setHeight(entity.getHeight());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioAsset> toDomainList(List<StudioAssetPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioAssetConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
