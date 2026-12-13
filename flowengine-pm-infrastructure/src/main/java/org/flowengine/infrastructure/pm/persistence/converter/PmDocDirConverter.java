package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmDocDirPO;
import org.flowengine.pm.domain.model.entity.PmDocDir;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmDocDir 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmDocDirConverter {

    private PmDocDirConverter() {
    }

    public static PmDocDir toDomain(PmDocDirPO po) {
        if (po == null) {
            return null;
        }
        PmDocDir entity = new PmDocDir();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setParentId(po.getParentId());
        entity.setName(po.getName());
        entity.setSortNo(po.getSortNo());
        entity.setReadonlyRole(po.getReadonlyRole());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmDocDirPO toPO(PmDocDir entity) {
        if (entity == null) {
            return null;
        }
        PmDocDirPO po = new PmDocDirPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setParentId(entity.getParentId());
        po.setName(entity.getName());
        po.setSortNo(entity.getSortNo());
        po.setReadonlyRole(entity.getReadonlyRole());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmDocDir> toDomainList(List<PmDocDirPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmDocDirConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
