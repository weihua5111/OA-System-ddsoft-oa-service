package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmBudgetItemPO;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmBudgetItem 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmBudgetItemConverter {

    private PmBudgetItemConverter() {
    }

    public static PmBudgetItem toDomain(PmBudgetItemPO po) {
        if (po == null) {
            return null;
        }
        PmBudgetItem entity = new PmBudgetItem();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setSubject(po.getSubject());
        entity.setStageId(po.getStageId());
        entity.setName(po.getName());
        entity.setPlannedAmount(po.getPlannedAmount());
        entity.setCommittedAmount(po.getCommittedAmount());
        entity.setRemark(po.getRemark());
        entity.setVersion(po.getVersion());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmBudgetItemPO toPO(PmBudgetItem entity) {
        if (entity == null) {
            return null;
        }
        PmBudgetItemPO po = new PmBudgetItemPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setSubject(entity.getSubject());
        po.setStageId(entity.getStageId());
        po.setName(entity.getName());
        po.setPlannedAmount(entity.getPlannedAmount());
        po.setCommittedAmount(entity.getCommittedAmount());
        po.setRemark(entity.getRemark());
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
    public static List<PmBudgetItem> toDomainList(List<PmBudgetItemPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmBudgetItemConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
