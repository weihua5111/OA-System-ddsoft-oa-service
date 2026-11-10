package org.flowengine.okr.infrastructure.persistence.converter;

import org.flowengine.okr.domain.entity.FeOkrRelation;
import org.flowengine.okr.infrastructure.persistence.FeOkrRelationPO;

/**
 * 20261110-chenweihua
 * FeOkrRelation 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 * <p>逐字段赋值，漏字段会被 OkrConverterFieldCompletenessTest 的往返比对测红（两侧字段名必须完全一致）。
 */
public final class FeOkrRelationConverter {

    private FeOkrRelationConverter() {
    }

    public static FeOkrRelation toDomain(FeOkrRelationPO po) {
        if (po == null) {
            return null;
        }
        FeOkrRelation entity = new FeOkrRelation();
        entity.setId(po.getId());
        entity.setSourceType(po.getSourceType());
        entity.setSourceId(po.getSourceId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeOkrRelationPO toPO(FeOkrRelation entity) {
        if (entity == null) {
            return null;
        }
        FeOkrRelationPO po = new FeOkrRelationPO();
        po.setId(entity.getId());
        po.setSourceType(entity.getSourceType());
        po.setSourceId(entity.getSourceId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
