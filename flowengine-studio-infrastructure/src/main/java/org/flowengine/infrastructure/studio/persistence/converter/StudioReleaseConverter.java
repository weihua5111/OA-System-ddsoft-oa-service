package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioReleasePO;
import org.flowengine.studio.domain.model.entity.StudioRelease;

import java.util.ArrayList;
import java.util.List;

/** Studio 发布/导出记录 PO ↔ 领域实体转换。 */
public final class StudioReleaseConverter {

    private StudioReleaseConverter() {
    }

    public static StudioRelease toDomain(StudioReleasePO po) {
        if (po == null) {
            return null;
        }
        return new StudioRelease()
                .setId(po.getId())
                .setProjectId(po.getProjectId())
                .setKind(po.getKind())
                .setReleaseLabel(po.getReleaseLabel())
                .setSnapshotJson(po.getSnapshotJson())
                .setPageCount(po.getPageCount())
                .setStatus(po.getStatus())
                .setContentDigest(po.getContentDigest())
                .setVersion(po.getVersion())
                .setCreatedBy(po.getCreatedBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateTime(po.getUpdateTime());
    }

    public static StudioReleasePO toPO(StudioRelease entity) {
        if (entity == null) {
            return null;
        }
        return new StudioReleasePO()
                .setId(entity.getId())
                .setProjectId(entity.getProjectId())
                .setKind(entity.getKind())
                .setReleaseLabel(entity.getReleaseLabel())
                .setSnapshotJson(entity.getSnapshotJson())
                .setPageCount(entity.getPageCount())
                .setStatus(entity.getStatus())
                .setContentDigest(entity.getContentDigest())
                .setVersion(entity.getVersion())
                .setCreatedBy(entity.getCreatedBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateTime(entity.getUpdateTime());
    }

    public static List<StudioRelease> toDomainList(List<StudioReleasePO> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<StudioRelease> list = new ArrayList<>(rows.size());
        for (StudioReleasePO row : rows) {
            list.add(toDomain(row));
        }
        return list;
    }
}