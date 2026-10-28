package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmTarget;
import org.flowengine.crm.infrastructure.persistence.FeCrmTargetPO;

/**
 * 20261026-chenweihua
 * FeCrmTarget 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmTargetConverter {

    private FeCrmTargetConverter() {
    }

    public static FeCrmTarget toDomain(FeCrmTargetPO po) {
        if (po == null) {
            return null;
        }
        FeCrmTarget entity = new FeCrmTarget();
        entity.setId(po.getId());
        entity.setTargetNo(po.getTargetNo());
        entity.setTargetName(po.getTargetName());
        entity.setScope(po.getScope());
        entity.setMetric(po.getMetric());
        entity.setTargetAmount(po.getTargetAmount());
        entity.setTargetCount(po.getTargetCount());
        entity.setAchievedAmount(po.getAchievedAmount());
        entity.setAchievedCount(po.getAchievedCount());
        entity.setPeriod(po.getPeriod());
        entity.setYear(po.getYear());
        entity.setMonth(po.getMonth());
        entity.setQuarter(po.getQuarter());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmTargetPO toPO(FeCrmTarget entity) {
        if (entity == null) {
            return null;
        }
        FeCrmTargetPO po = new FeCrmTargetPO();
        po.setId(entity.getId());
        po.setTargetNo(entity.getTargetNo());
        po.setTargetName(entity.getTargetName());
        po.setScope(entity.getScope());
        po.setMetric(entity.getMetric());
        po.setTargetAmount(entity.getTargetAmount());
        po.setTargetCount(entity.getTargetCount());
        po.setAchievedAmount(entity.getAchievedAmount());
        po.setAchievedCount(entity.getAchievedCount());
        po.setPeriod(entity.getPeriod());
        po.setYear(entity.getYear());
        po.setMonth(entity.getMonth());
        po.setQuarter(entity.getQuarter());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setRemark(entity.getRemark());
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
