package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmActivityPO;
import org.flowengine.pm.domain.model.entity.PmActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmActivity 领域实体 ↔ 持久化对象转换器（M4 pm P2b：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmActivityConverter {

    private PmActivityConverter() {
    }

    public static PmActivity toDomain(PmActivityPO po) {
        if (po == null) {
            return null;
        }
        PmActivity entity = new PmActivity();
        entity.setId(po.getId());
        entity.setProjectId(po.getProjectId());
        entity.setTargetType(po.getTargetType());
        entity.setTargetId(po.getTargetId());
        entity.setAction(po.getAction());
        entity.setFieldDiffs(po.getFieldDiffs());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        return entity;
    }

    public static PmActivityPO toPO(PmActivity entity) {
        if (entity == null) {
            return null;
        }
        PmActivityPO po = new PmActivityPO();
        po.setId(entity.getId());
        po.setProjectId(entity.getProjectId());
        po.setTargetType(entity.getTargetType());
        po.setTargetId(entity.getTargetId());
        po.setAction(entity.getAction());
        po.setFieldDiffs(entity.getFieldDiffs());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致），null 返回空列表 */
    public static List<PmActivity> toDomainList(List<PmActivityPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmActivityConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
