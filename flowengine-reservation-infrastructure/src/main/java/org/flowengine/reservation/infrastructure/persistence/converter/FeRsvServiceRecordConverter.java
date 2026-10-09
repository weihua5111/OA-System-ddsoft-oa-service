package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvServiceRecord;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceRecordPO;

/**
 * 20261009-chenweihua
 * FeRsvServiceRecord 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceRecordConverter {

    private FeRsvServiceRecordConverter() {
    }

    public static FeRsvServiceRecord toDomain(FeRsvServiceRecordPO po) {
        if (po == null) {
            return null;
        }
        FeRsvServiceRecord entity = new FeRsvServiceRecord();
        entity.setId(po.getId());
        entity.setOrderId(po.getOrderId());
        entity.setRecordNo(po.getRecordNo());
        entity.setServiceFormId(po.getServiceFormId());
        entity.setServiceFormVersion(po.getServiceFormVersion());
        entity.setServiceData(po.getServiceData());
        entity.setActualStartTime(po.getActualStartTime());
        entity.setActualEndTime(po.getActualEndTime());
        entity.setDurationMinutes(po.getDurationMinutes());
        entity.setPlace(po.getPlace());
        entity.setParticipants(po.getParticipants());
        entity.setProcessNote(po.getProcessNote());
        entity.setCheckinType(po.getCheckinType());
        entity.setCheckinTime(po.getCheckinTime());
        entity.setCheckinLocation(po.getCheckinLocation());
        entity.setAbnormalFlag(po.getAbnormalFlag());
        entity.setAbnormalReason(po.getAbnormalReason());
        entity.setOperatorId(po.getOperatorId());
        entity.setStatus(po.getStatus());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServiceRecordPO toPO(FeRsvServiceRecord entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServiceRecordPO po = new FeRsvServiceRecordPO();
        po.setId(entity.getId());
        po.setOrderId(entity.getOrderId());
        po.setRecordNo(entity.getRecordNo());
        po.setServiceFormId(entity.getServiceFormId());
        po.setServiceFormVersion(entity.getServiceFormVersion());
        po.setServiceData(entity.getServiceData());
        po.setActualStartTime(entity.getActualStartTime());
        po.setActualEndTime(entity.getActualEndTime());
        po.setDurationMinutes(entity.getDurationMinutes());
        po.setPlace(entity.getPlace());
        po.setParticipants(entity.getParticipants());
        po.setProcessNote(entity.getProcessNote());
        po.setCheckinType(entity.getCheckinType());
        po.setCheckinTime(entity.getCheckinTime());
        po.setCheckinLocation(entity.getCheckinLocation());
        po.setAbnormalFlag(entity.getAbnormalFlag());
        po.setAbnormalReason(entity.getAbnormalReason());
        po.setOperatorId(entity.getOperatorId());
        po.setStatus(entity.getStatus());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
