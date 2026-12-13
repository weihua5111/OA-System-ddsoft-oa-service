package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioViewSessionPO;
import org.flowengine.studio.domain.model.entity.StudioViewSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioViewSession 领域实体 ↔ 持久化对象转换器（M4 studio B1 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioViewSessionConverter {

    private StudioViewSessionConverter() {
    }

    public static StudioViewSession toDomain(StudioViewSessionPO po) {
        if (po == null) {
            return null;
        }
        StudioViewSession entity = new StudioViewSession();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setProjectId(po.getProjectId());
        entity.setPageId(po.getPageId());
        entity.setViewX(po.getViewX());
        entity.setViewY(po.getViewY());
        entity.setViewZoom(po.getViewZoom());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioViewSessionPO toPO(StudioViewSession entity) {
        if (entity == null) {
            return null;
        }
        StudioViewSessionPO po = new StudioViewSessionPO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setProjectId(entity.getProjectId());
        po.setPageId(entity.getPageId());
        po.setViewX(entity.getViewX());
        po.setViewY(entity.getViewY());
        po.setViewZoom(entity.getViewZoom());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioViewSession> toDomainList(List<StudioViewSessionPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioViewSessionConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
