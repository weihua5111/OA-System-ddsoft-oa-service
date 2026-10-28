package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsRecordPO;

/**
 * 20261026-chenweihua
 * FeCrmSmsRecord 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmSmsRecordConverter {

    private FeCrmSmsRecordConverter() {
    }

    public static FeCrmSmsRecord toDomain(FeCrmSmsRecordPO po) {
        if (po == null) {
            return null;
        }
        FeCrmSmsRecord entity = new FeCrmSmsRecord();
        entity.setId(po.getId());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        entity.setReceiverPhone(po.getReceiverPhone());
        entity.setContent(po.getContent());
        entity.setStatus(po.getStatus());
        entity.setSendTime(po.getSendTime());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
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

    public static FeCrmSmsRecordPO toPO(FeCrmSmsRecord entity) {
        if (entity == null) {
            return null;
        }
        FeCrmSmsRecordPO po = new FeCrmSmsRecordPO();
        po.setId(entity.getId());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        po.setReceiverPhone(entity.getReceiverPhone());
        po.setContent(entity.getContent());
        po.setStatus(entity.getStatus());
        po.setSendTime(entity.getSendTime());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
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
