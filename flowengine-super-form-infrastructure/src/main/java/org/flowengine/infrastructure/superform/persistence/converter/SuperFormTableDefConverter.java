package org.flowengine.infrastructure.superform.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.superform.persistence.SuperFormTableDefPO;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;

/** SuperFormTableDef 领域实体 ↔ 持久化对象转换器（M4 super-form 批：字段集差分=0，含 null 语义；快照固化缺省规则留域实体）。 */
public final class SuperFormTableDefConverter {

    private SuperFormTableDefConverter() {
    }

    public static SuperFormTableDef toDomain(SuperFormTableDefPO po) {
        if (po == null) {
            return null;
        }
        SuperFormTableDef entity = new SuperFormTableDef();
        entity.setId(po.getId());
        entity.setConfigId(po.getConfigId());
        entity.setTableName(po.getTableName());
        entity.setColumnJson(po.getColumnJson());
        entity.setStatus(po.getStatus());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static SuperFormTableDefPO toPO(SuperFormTableDef entity) {
        if (entity == null) {
            return null;
        }
        SuperFormTableDefPO po = new SuperFormTableDefPO();
        po.setId(entity.getId());
        po.setConfigId(entity.getConfigId());
        po.setTableName(entity.getTableName());
        po.setColumnJson(entity.getColumnJson());
        po.setStatus(entity.getStatus());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<SuperFormTableDef> toDomainList(List<SuperFormTableDefPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SuperFormTableDefConverter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
