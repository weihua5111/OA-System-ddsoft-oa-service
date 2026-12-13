package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioCollabSnapshotPO;
import org.flowengine.studio.domain.model.entity.StudioCollabSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioCollabSnapshot 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioCollabSnapshotConverter {

    private StudioCollabSnapshotConverter() {
    }

    public static StudioCollabSnapshot toDomain(StudioCollabSnapshotPO po) {
        if (po == null) {
            return null;
        }
        StudioCollabSnapshot entity = new StudioCollabSnapshot();
        entity.setProjectId(po.getProjectId());
        entity.setSeq(po.getSeq());
        entity.setPages(po.getPages());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static StudioCollabSnapshotPO toPO(StudioCollabSnapshot entity) {
        if (entity == null) {
            return null;
        }
        StudioCollabSnapshotPO po = new StudioCollabSnapshotPO();
        po.setProjectId(entity.getProjectId());
        po.setSeq(entity.getSeq());
        po.setPages(entity.getPages());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioCollabSnapshot> toDomainList(List<StudioCollabSnapshotPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioCollabSnapshotConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
