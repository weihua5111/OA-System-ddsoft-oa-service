package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmViewConfigPO;
import org.flowengine.pm.domain.model.entity.PmViewConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmViewConfig 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmViewConfigConverter {

    private PmViewConfigConverter() {
    }

    public static PmViewConfig toDomain(PmViewConfigPO po) {
        if (po == null) {
            return null;
        }
        PmViewConfig entity = new PmViewConfig();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setUserId(po.getUserId());
        entity.setViewType(po.getViewType());
        entity.setName(po.getName());
        entity.setScope(po.getScope());
        entity.setConfigJson(po.getConfigJson());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmViewConfigPO toPO(PmViewConfig entity) {
        if (entity == null) {
            return null;
        }
        PmViewConfigPO po = new PmViewConfigPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setUserId(entity.getUserId());
        po.setViewType(entity.getViewType());
        po.setName(entity.getName());
        po.setScope(entity.getScope());
        po.setConfigJson(entity.getConfigJson());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmViewConfig> toDomainList(List<PmViewConfigPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmViewConfigConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
