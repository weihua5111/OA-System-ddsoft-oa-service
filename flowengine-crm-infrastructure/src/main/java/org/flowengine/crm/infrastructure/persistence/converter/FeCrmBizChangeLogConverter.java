package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.infrastructure.persistence.FeCrmBizChangeLogPO;

/**
 * FeCrmBizChangeLog 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmBizChangeLogConverter {

    private FeCrmBizChangeLogConverter() {
    }

    public static FeCrmBizChangeLog toDomain(FeCrmBizChangeLogPO po) {
        if (po == null) {
            return null;
        }
        FeCrmBizChangeLog entity = new FeCrmBizChangeLog();
        entity.setId(po.getId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        entity.setChangeType(po.getChangeType());
        entity.setChangeField(po.getChangeField());
        entity.setOldValue(po.getOldValue());
        entity.setNewValue(po.getNewValue());
        entity.setReason(po.getReason());
        entity.setOperatorId(po.getOperatorId());
        entity.setOperatorName(po.getOperatorName());
        entity.setDeptId(po.getDeptId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmBizChangeLogPO toPO(FeCrmBizChangeLog entity) {
        if (entity == null) {
            return null;
        }
        FeCrmBizChangeLogPO po = new FeCrmBizChangeLogPO();
        po.setId(entity.getId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        po.setChangeType(entity.getChangeType());
        po.setChangeField(entity.getChangeField());
        po.setOldValue(entity.getOldValue());
        po.setNewValue(entity.getNewValue());
        po.setReason(entity.getReason());
        po.setOperatorId(entity.getOperatorId());
        po.setOperatorName(entity.getOperatorName());
        po.setDeptId(entity.getDeptId());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
