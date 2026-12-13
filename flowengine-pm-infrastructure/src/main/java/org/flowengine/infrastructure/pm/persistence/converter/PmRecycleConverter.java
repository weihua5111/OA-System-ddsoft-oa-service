package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmRecyclePO;
import org.flowengine.pm.domain.model.entity.PmRecycle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmRecycle 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmRecycleConverter {

    private PmRecycleConverter() {
    }

    public static PmRecycle toDomain(PmRecyclePO po) {
        if (po == null) {
            return null;
        }
        PmRecycle entity = new PmRecycle();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setTargetName(po.getTargetName());
        entity.setCascadeJson(po.getCascadeJson());
        entity.setDeletedBy(po.getDeletedBy());
        entity.setDeletedName(po.getDeletedName());
        entity.setDeletedAt(po.getDeletedAt());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static PmRecyclePO toPO(PmRecycle entity) {
        if (entity == null) {
            return null;
        }
        PmRecyclePO po = new PmRecyclePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setTargetName(entity.getTargetName());
        po.setCascadeJson(entity.getCascadeJson());
        po.setDeletedBy(entity.getDeletedBy());
        po.setDeletedName(entity.getDeletedName());
        po.setDeletedAt(entity.getDeletedAt());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmRecycle> toDomainList(List<PmRecyclePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmRecycleConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
