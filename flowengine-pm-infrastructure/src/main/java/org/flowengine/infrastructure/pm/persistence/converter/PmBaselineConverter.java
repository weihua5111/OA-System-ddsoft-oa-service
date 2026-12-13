package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmBaselinePO;
import org.flowengine.pm.domain.model.entity.PmBaseline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmBaseline 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmBaselineConverter {

    private PmBaselineConverter() {
    }

    public static PmBaseline toDomain(PmBaselinePO po) {
        if (po == null) {
            return null;
        }
        PmBaseline entity = new PmBaseline();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setVersionNo(po.getVersionNo());
        entity.setName(po.getName());
        entity.setChangeId(po.getChangeId());
        entity.setFrozenId(po.getFrozenId());
        entity.setFrozenName(po.getFrozenName());
        entity.setFrozenAt(po.getFrozenAt());
        entity.setRemark(po.getRemark());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmBaselinePO toPO(PmBaseline entity) {
        if (entity == null) {
            return null;
        }
        PmBaselinePO po = new PmBaselinePO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setVersionNo(entity.getVersionNo());
        po.setName(entity.getName());
        po.setChangeId(entity.getChangeId());
        po.setFrozenId(entity.getFrozenId());
        po.setFrozenName(entity.getFrozenName());
        po.setFrozenAt(entity.getFrozenAt());
        po.setRemark(entity.getRemark());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmBaseline> toDomainList(List<PmBaselinePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmBaselineConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
