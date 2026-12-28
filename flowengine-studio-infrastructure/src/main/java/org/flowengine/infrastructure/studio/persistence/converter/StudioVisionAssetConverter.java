package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioVisionAssetPO;
import org.flowengine.studio.domain.ai.vision.StudioVisionAsset;

/** StudioVisionAsset 领域实体 <-> 持久化对象转换器（STUDIO-AI-21）。 */
public final class StudioVisionAssetConverter {

    private StudioVisionAssetConverter() {
    }

    public static StudioVisionAsset toDomain(StudioVisionAssetPO po) {
        if (po == null) {
            return null;
        }
        return new StudioVisionAsset()
                .setId(po.getId())
                .setTenantId(po.getTenantId())
                .setProjectId(po.getProjectId())
                .setOwnerId(po.getOwnerId())
                .setAssetName(po.getAssetName())
                .setFormat(po.getFormat())
                .setMimeType(po.getMimeType())
                .setFileSize(po.getFileSize())
                .setWidth(po.getWidth())
                .setHeight(po.getHeight())
                .setSha256(po.getSha256())
                .setStorageRef(po.getStorageRef())
                .setExifStripped(po.getExifStripped())
                .setMetadataStripped(po.getMetadataStripped())
                .setVirusScanStatus(po.getVirusScanStatus())
                .setStatus(po.getStatus())
                .setCreateBy(po.getCreateBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateBy(po.getUpdateBy())
                .setUpdateTime(po.getUpdateTime())
                .setDelFlag(po.getDelFlag());
    }

    public static StudioVisionAssetPO toPO(StudioVisionAsset entity) {
        if (entity == null) {
            return null;
        }
        return new StudioVisionAssetPO()
                .setId(entity.getId())
                .setTenantId(entity.getTenantId())
                .setProjectId(entity.getProjectId())
                .setOwnerId(entity.getOwnerId())
                .setAssetName(entity.getAssetName())
                .setFormat(entity.getFormat())
                .setMimeType(entity.getMimeType())
                .setFileSize(entity.getFileSize())
                .setWidth(entity.getWidth())
                .setHeight(entity.getHeight())
                .setSha256(entity.getSha256())
                .setStorageRef(entity.getStorageRef())
                .setExifStripped(entity.getExifStripped())
                .setMetadataStripped(entity.getMetadataStripped())
                .setVirusScanStatus(entity.getVirusScanStatus())
                .setStatus(entity.getStatus())
                .setCreateBy(entity.getCreateBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateBy(entity.getUpdateBy())
                .setUpdateTime(entity.getUpdateTime())
                .setDelFlag(entity.getDelFlag());
    }
}
