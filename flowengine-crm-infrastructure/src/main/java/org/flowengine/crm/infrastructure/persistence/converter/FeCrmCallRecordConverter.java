package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.infrastructure.persistence.FeCrmCallRecordPO;

/**
 * 20261026-chenweihua
 * FeCrmCallRecord 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmCallRecordConverter {

    private FeCrmCallRecordConverter() {
    }

    public static FeCrmCallRecord toDomain(FeCrmCallRecordPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCallRecord entity = new FeCrmCallRecord();
        entity.setId(po.getId());
        entity.setCallNo(po.getCallNo());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        entity.setCallerId(po.getCallerId());
        entity.setCallerName(po.getCallerName());
        entity.setCalleePhone(po.getCalleePhone());
        entity.setDirection(po.getDirection());
        entity.setDuration(po.getDuration());
        entity.setStatus(po.getStatus());
        entity.setRecordUrl(po.getRecordUrl());
        entity.setCallTime(po.getCallTime());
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

    public static FeCrmCallRecordPO toPO(FeCrmCallRecord entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCallRecordPO po = new FeCrmCallRecordPO();
        po.setId(entity.getId());
        po.setCallNo(entity.getCallNo());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        po.setCallerId(entity.getCallerId());
        po.setCallerName(entity.getCallerName());
        po.setCalleePhone(entity.getCalleePhone());
        po.setDirection(entity.getDirection());
        po.setDuration(entity.getDuration());
        po.setStatus(entity.getStatus());
        po.setRecordUrl(entity.getRecordUrl());
        po.setCallTime(entity.getCallTime());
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
