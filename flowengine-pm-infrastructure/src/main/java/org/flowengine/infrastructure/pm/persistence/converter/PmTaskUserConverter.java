package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmTaskUserPO;
import org.flowengine.pm.domain.model.entity.PmTaskUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmTaskUser 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmTaskUserConverter {

    private PmTaskUserConverter() {
    }

    public static PmTaskUser toDomain(PmTaskUserPO po) {
        if (po == null) {
            return null;
        }
        PmTaskUser entity = new PmTaskUser();
        entity.setId(po.getId());
        entity.setTaskId(po.getTaskId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setKind(po.getKind());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmTaskUserPO toPO(PmTaskUser entity) {
        if (entity == null) {
            return null;
        }
        PmTaskUserPO po = new PmTaskUserPO();
        po.setId(entity.getId());
        po.setTaskId(entity.getTaskId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setKind(entity.getKind());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmTaskUser> toDomainList(List<PmTaskUserPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmTaskUserConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
