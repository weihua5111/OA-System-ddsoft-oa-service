package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmRulePO;
import org.flowengine.pm.domain.model.entity.PmRule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmRule 领域实体 ↔ 持久化对象转换器（M4 pm P2：字段集差分=0，含 version/updateTime/null 语义）。 */
public final class PmRuleConverter {

    private PmRuleConverter() {
    }

    public static PmRule toDomain(PmRulePO po) {
        if (po == null) {
            return null;
        }
        PmRule entity = new PmRule();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setName(po.getName());
        entity.setTriggerType(po.getTriggerType());
        entity.setTriggerConfigJson(po.getTriggerConfigJson());
        entity.setConditionJson(po.getConditionJson());
        entity.setActionsJson(po.getActionsJson());
        entity.setEnabled(po.getEnabled());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmRulePO toPO(PmRule entity) {
        if (entity == null) {
            return null;
        }
        PmRulePO po = new PmRulePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setName(entity.getName());
        po.setTriggerType(entity.getTriggerType());
        po.setTriggerConfigJson(entity.getTriggerConfigJson());
        po.setConditionJson(entity.getConditionJson());
        po.setActionsJson(entity.getActionsJson());
        po.setEnabled(entity.getEnabled());
        po.setVersion(entity.getVersion());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmRule> toDomainList(List<PmRulePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmRuleConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
