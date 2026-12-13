package org.flowengine.infrastructure.pm.persistence.converter;

import org.flowengine.infrastructure.pm.persistence.PmRatePO;
import org.flowengine.pm.domain.model.entity.PmRate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** PmRate 领域实体 ↔ 持久化对象转换器（M4 pm P1：字段集差分=0，含 updateTime/null 语义）。 */
public final class PmRateConverter {

    private PmRateConverter() {
    }

    public static PmRate toDomain(PmRatePO po) {
        if (po == null) {
            return null;
        }
        PmRate entity = new PmRate();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setUserName(po.getUserName());
        entity.setRoleCode(po.getRoleCode());
        entity.setRate(po.getRate());
        entity.setEffectiveFrom(po.getEffectiveFrom());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static PmRatePO toPO(PmRate entity) {
        if (entity == null) {
            return null;
        }
        PmRatePO po = new PmRatePO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setUserName(entity.getUserName());
        po.setRoleCode(entity.getRoleCode());
        po.setRate(entity.getRate());
        po.setEffectiveFrom(entity.getEffectiveFrom());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（调用方存在原地排序，口径与 Mapper 直返一致） */
    public static List<PmRate> toDomainList(List<PmRatePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(PmRateConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
