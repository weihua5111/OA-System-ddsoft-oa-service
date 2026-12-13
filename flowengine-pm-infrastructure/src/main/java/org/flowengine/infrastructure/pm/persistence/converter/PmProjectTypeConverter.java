package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmProjectTypePO;
import org.flowengine.pm.domain.model.entity.PmProjectType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmProjectType 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmProjectTypeConverter {

    private PmProjectTypeConverter() {
    }

    public static PmProjectType toDomain(PmProjectTypePO po) {
        if (po == null) {
            return null;
        }
        PmProjectType entity = new PmProjectType();
        entity.setId(po.getId());
        entity.setTypeCode(po.getTypeCode());
        entity.setName(po.getName());
        entity.setIcon(po.getIcon());
        entity.setDescription(po.getDescription());
        entity.setConfigJson(po.getConfigJson());
        entity.setVersion(po.getVersion());
        entity.setStatus(po.getStatus());
        entity.setIsBuiltin(po.getIsBuiltin());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmProjectTypePO toPO(PmProjectType entity) {
        if (entity == null) {
            return null;
        }
        PmProjectTypePO po = new PmProjectTypePO();
        po.setId(entity.getId());
        po.setTypeCode(entity.getTypeCode());
        po.setName(entity.getName());
        po.setIcon(entity.getIcon());
        po.setDescription(entity.getDescription());
        po.setConfigJson(entity.getConfigJson());
        po.setVersion(entity.getVersion());
        po.setStatus(entity.getStatus());
        po.setIsBuiltin(entity.getIsBuiltin());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmProjectType> toDomainList(List<PmProjectTypePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmProjectTypeConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
