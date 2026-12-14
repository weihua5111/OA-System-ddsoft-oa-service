package org.flowengine.infrastructure.avue.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.infrastructure.avue.persistence.FeAvueBindingPO;

/** FeAvueBinding 领域实体 ↔ 持久化对象转换器（M4 avue 批：字段集差分=0，含 null 语义；isBound/isCrudBehavior 纯规则留域实体）。 */
public final class FeAvueBindingConverter {

    private FeAvueBindingConverter() {
    }

    public static FeAvueBinding toDomain(FeAvueBindingPO po) {
        if (po == null) {
            return null;
        }
        FeAvueBinding entity = new FeAvueBinding();
        entity.setId(po.getId());
        entity.setConfigId(po.getConfigId());
        entity.setBindType(po.getBindType());
        entity.setFormId(po.getFormId());
        entity.setFormKey(po.getFormKey());
        entity.setFormVersion(po.getFormVersion());
        entity.setFlowId(po.getFlowId());
        entity.setStepKey(po.getStepKey());
        entity.setAddBehavior(po.getAddBehavior());
        entity.setProcKey(po.getProcKey());
        entity.setInstanceColumns(po.getInstanceColumns());
        entity.setRowScope(po.getRowScope());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static FeAvueBindingPO toPO(FeAvueBinding entity) {
        if (entity == null) {
            return null;
        }
        FeAvueBindingPO po = new FeAvueBindingPO();
        po.setId(entity.getId());
        po.setConfigId(entity.getConfigId());
        po.setBindType(entity.getBindType());
        po.setFormId(entity.getFormId());
        po.setFormKey(entity.getFormKey());
        po.setFormVersion(entity.getFormVersion());
        po.setFlowId(entity.getFlowId());
        po.setStepKey(entity.getStepKey());
        po.setAddBehavior(entity.getAddBehavior());
        po.setProcKey(entity.getProcKey());
        po.setInstanceColumns(entity.getInstanceColumns());
        po.setRowScope(entity.getRowScope());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    public static List<FeAvueBinding> toDomainList(List<FeAvueBindingPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(FeAvueBindingConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
