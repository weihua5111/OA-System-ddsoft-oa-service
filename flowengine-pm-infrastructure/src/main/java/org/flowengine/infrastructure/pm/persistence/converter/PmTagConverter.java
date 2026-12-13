package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmTagPO;
import org.flowengine.pm.domain.model.entity.PmTag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmTag 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmTagConverter {

    private PmTagConverter() {
    }

    public static PmTag toDomain(PmTagPO po) {
        if (po == null) {
            return null;
        }
        PmTag entity = new PmTag();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setColor(po.getColor());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmTagPO toPO(PmTag entity) {
        if (entity == null) {
            return null;
        }
        PmTagPO po = new PmTagPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setColor(entity.getColor());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmTag> toDomainList(List<PmTagPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmTagConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
