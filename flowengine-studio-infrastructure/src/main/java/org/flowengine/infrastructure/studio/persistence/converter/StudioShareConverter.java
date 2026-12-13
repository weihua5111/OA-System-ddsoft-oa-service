package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioSharePO;
import org.flowengine.studio.domain.model.entity.StudioShare;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioShare 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioShareConverter {

    private StudioShareConverter() {
    }

    public static StudioShare toDomain(StudioSharePO po) {
        if (po == null) {
            return null;
        }
        StudioShare entity = new StudioShare();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setToken(po.getToken());
        entity.setTokenHash(po.getTokenHash());
        entity.setPermission(po.getPermission());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioSharePO toPO(StudioShare entity) {
        if (entity == null) {
            return null;
        }
        StudioSharePO po = new StudioSharePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setToken(entity.getToken());
        po.setTokenHash(entity.getTokenHash());
        po.setPermission(entity.getPermission());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioShare> toDomainList(List<StudioSharePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioShareConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
