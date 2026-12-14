package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstancePO;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;

/** SuperFormInstance 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含瞬态 records 列逐字承接；权限/协作规则留域实体）。 */
public final class SuperFormInstanceConverter {

    private SuperFormInstanceConverter() {
    }

    public static SuperFormInstance toDomain(SuperFormInstancePO po) {
        if (po == null) {
            return null;
        }
        SuperFormInstance entity = new SuperFormInstance();
        entity.setId(po.getId());
        entity.setConfigId(po.getConfigId());
        entity.setBizKey(po.getBizKey());
        entity.setTitle(po.getTitle());
        entity.setStatus(po.getStatus());
        entity.setOwnerId(po.getOwnerId());
        entity.setCollaboratorIds(po.getCollaboratorIds());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setRecords(po.getRecords());
        return entity;
    }

    public static SuperFormInstancePO toPO(SuperFormInstance entity) {
        if (entity == null) {
            return null;
        }
        SuperFormInstancePO po = new SuperFormInstancePO();
        po.setId(entity.getId());
        po.setConfigId(entity.getConfigId());
        po.setBizKey(entity.getBizKey());
        po.setTitle(entity.getTitle());
        po.setStatus(entity.getStatus());
        po.setOwnerId(entity.getOwnerId());
        po.setCollaboratorIds(entity.getCollaboratorIds());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setRecords(entity.getRecords());
        return po;
    }

    public static List<SuperFormInstance> toDomainList(List<SuperFormInstancePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormInstanceConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
