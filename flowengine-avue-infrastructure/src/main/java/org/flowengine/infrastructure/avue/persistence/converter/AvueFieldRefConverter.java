package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.AvueFieldRef;
import org.flowengine.infrastructure.avue.persistence.AvueFieldRefPO;

/** AvueFieldRef 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 null 语义）。 */
public final class AvueFieldRefConverter {

    private AvueFieldRefConverter() {
    }

    public static AvueFieldRef toDomain(AvueFieldRefPO po) {
        if (po == null) {
            return null;
        }
        AvueFieldRef entity = new AvueFieldRef();
        entity.setId(po.getId());
        entity.setConfigId(po.getConfigId());
        entity.setFieldProp(po.getFieldProp());
        entity.setRefType(po.getRefType());
        entity.setRefConfig(po.getRefConfig());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static AvueFieldRefPO toPO(AvueFieldRef entity) {
        if (entity == null) {
            return null;
        }
        AvueFieldRefPO po = new AvueFieldRefPO();
        po.setId(entity.getId());
        po.setConfigId(entity.getConfigId());
        po.setFieldProp(entity.getFieldProp());
        po.setRefType(entity.getRefType());
        po.setRefConfig(entity.getRefConfig());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<AvueFieldRef> toDomainList(List<AvueFieldRefPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(AvueFieldRefConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
