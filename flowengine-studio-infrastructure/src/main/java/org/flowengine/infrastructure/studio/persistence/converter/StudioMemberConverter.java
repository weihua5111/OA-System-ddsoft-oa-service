package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioMemberPO;
import org.flowengine.studio.domain.model.entity.StudioMember;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioMember 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioMemberConverter {

    private StudioMemberConverter() {
    }

    public static StudioMember toDomain(StudioMemberPO po) {
        if (po == null) {
            return null;
        }
        StudioMember entity = new StudioMember();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setRole(po.getRole());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioMemberPO toPO(StudioMember entity) {
        if (entity == null) {
            return null;
        }
        StudioMemberPO po = new StudioMemberPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setRole(entity.getRole());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioMember> toDomainList(List<StudioMemberPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioMemberConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
