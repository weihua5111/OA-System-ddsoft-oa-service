package org.flowengine.infrastructure.hr.persistence.converter;

import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
import org.flowengine.infrastructure.hr.persistence.HrPerfIndicatorPO;

/**
 * HrPerfIndicator 领域实体 ↔ 持久化对象转换器（M4 H1，全字段双向映射，字段集差分=0，null 入参返回 null）。
 */
public final class HrPerfIndicatorConverter {

    private HrPerfIndicatorConverter() {
    }

    public static HrPerfIndicator toDomain(HrPerfIndicatorPO po) {
        if (po == null) {
            return null;
        }
        HrPerfIndicator entity = new HrPerfIndicator();
        entity.setId(po.getId());
        entity.setName(po.getName());
        entity.setDefinition(po.getDefinition());
        entity.setDataSource(po.getDataSource());
        entity.setWeightMin(po.getWeightMin());
        entity.setWeightMax(po.getWeightMax());
        entity.setSequence(po.getSequence());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static HrPerfIndicatorPO toPO(HrPerfIndicator entity) {
        if (entity == null) {
            return null;
        }
        HrPerfIndicatorPO po = new HrPerfIndicatorPO();
        po.setId(entity.getId());
        po.setName(entity.getName());
        po.setDefinition(entity.getDefinition());
        po.setDataSource(entity.getDataSource());
        po.setWeightMin(entity.getWeightMin());
        po.setWeightMax(entity.getWeightMax());
        po.setSequence(entity.getSequence());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
