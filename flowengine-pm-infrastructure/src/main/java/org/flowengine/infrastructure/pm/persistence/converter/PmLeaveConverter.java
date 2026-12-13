package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmLeavePO;
import org.flowengine.pm.domain.model.entity.PmLeave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmLeave 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmLeaveConverter {

    private PmLeaveConverter() {
    }

    public static PmLeave toDomain(PmLeavePO po) {
        if (po == null) {
            return null;
        }
        PmLeave entity = new PmLeave();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setLeaveDate(po.getLeaveDate());
        entity.setHours(po.getHours());
        entity.setReason(po.getReason());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmLeavePO toPO(PmLeave entity) {
        if (entity == null) {
            return null;
        }
        PmLeavePO po = new PmLeavePO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setLeaveDate(entity.getLeaveDate());
        po.setHours(entity.getHours());
        po.setReason(entity.getReason());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmLeave> toDomainList(List<PmLeavePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmLeaveConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
