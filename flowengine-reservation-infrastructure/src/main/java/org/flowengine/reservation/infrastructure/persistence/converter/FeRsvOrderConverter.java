package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPO;

/**
 * 20261009-chenweihua
 * FeRsvOrder 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvOrderConverter {

    private FeRsvOrderConverter() {
    }

    public static FeRsvOrder toDomain(FeRsvOrderPO po) {
        if (po == null) {
            return null;
        }
        FeRsvOrder entity = new FeRsvOrder();
        entity.setId(po.getId());
        entity.setOrderNo(po.getOrderNo());
        entity.setServiceId(po.getServiceId());
        entity.setSceneId(po.getSceneId());
        entity.setBizForm(po.getBizForm());
        entity.setPortalId(po.getPortalId());
        entity.setAssetId(po.getAssetId());
        entity.setParentOrderId(po.getParentOrderId());
        entity.setExternalApplicantId(po.getExternalApplicantId());
        entity.setServiceNameSnapshot(po.getServiceNameSnapshot());
        entity.setServiceType(po.getServiceType());
        entity.setApplicantUserId(po.getApplicantUserId());
        entity.setApplicantName(po.getApplicantName());
        entity.setApplicantDeptId(po.getApplicantDeptId());
        entity.setApplicantPhone(po.getApplicantPhone());
        entity.setApplicantType(po.getApplicantType());
        entity.setResourceId(po.getResourceId());
        entity.setAssigneeUserId(po.getAssigneeUserId());
        entity.setProviderNameSnapshot(po.getProviderNameSnapshot());
        entity.setProviderDeptId(po.getProviderDeptId());
        entity.setSlotId(po.getSlotId());
        entity.setSlotDate(po.getSlotDate());
        entity.setStartTime(po.getStartTime());
        entity.setEndTime(po.getEndTime());
        entity.setQuantity(po.getQuantity());
        entity.setStatus(po.getStatus());
        entity.setCurrentStep(po.getCurrentStep());
        entity.setPriority(po.getPriority());
        entity.setApprovalStatus(po.getApprovalStatus());
        entity.setApprovalOpinion(po.getApprovalOpinion());
        entity.setApplyFormId(po.getApplyFormId());
        entity.setApplyFormVersion(po.getApplyFormVersion());
        entity.setApplyFormContent(po.getApplyFormContent());
        entity.setApplyData(po.getApplyData());
        entity.setDispatchMode(po.getDispatchMode());
        entity.setDispatchSource(po.getDispatchSource());
        entity.setDispatchStatus(po.getDispatchStatus());
        entity.setPayStatus(po.getPayStatus());
        entity.setPayAmount(po.getPayAmount());
        entity.setCheckinCode(po.getCheckinCode());
        entity.setCheckinTime(po.getCheckinTime());
        entity.setActualStartTime(po.getActualStartTime());
        entity.setActualEndTime(po.getActualEndTime());
        entity.setNoshowFlag(po.getNoshowFlag());
        entity.setCancelType(po.getCancelType());
        entity.setCancelReason(po.getCancelReason());
        entity.setRejectReason(po.getRejectReason());
        entity.setCancelTime(po.getCancelTime());
        entity.setCancelBy(po.getCancelBy());
        entity.setSlaFirstResponseDue(po.getSlaFirstResponseDue());
        entity.setSlaResolveDue(po.getSlaResolveDue());
        entity.setSlaWarned(po.getSlaWarned());
        entity.setSource(po.getSource());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvOrderPO toPO(FeRsvOrder entity) {
        if (entity == null) {
            return null;
        }
        FeRsvOrderPO po = new FeRsvOrderPO();
        po.setId(entity.getId());
        po.setOrderNo(entity.getOrderNo());
        po.setServiceId(entity.getServiceId());
        po.setSceneId(entity.getSceneId());
        po.setBizForm(entity.getBizForm());
        po.setPortalId(entity.getPortalId());
        po.setAssetId(entity.getAssetId());
        po.setParentOrderId(entity.getParentOrderId());
        po.setExternalApplicantId(entity.getExternalApplicantId());
        po.setServiceNameSnapshot(entity.getServiceNameSnapshot());
        po.setServiceType(entity.getServiceType());
        po.setApplicantUserId(entity.getApplicantUserId());
        po.setApplicantName(entity.getApplicantName());
        po.setApplicantDeptId(entity.getApplicantDeptId());
        po.setApplicantPhone(entity.getApplicantPhone());
        po.setApplicantType(entity.getApplicantType());
        po.setResourceId(entity.getResourceId());
        po.setAssigneeUserId(entity.getAssigneeUserId());
        po.setProviderNameSnapshot(entity.getProviderNameSnapshot());
        po.setProviderDeptId(entity.getProviderDeptId());
        po.setSlotId(entity.getSlotId());
        po.setSlotDate(entity.getSlotDate());
        po.setStartTime(entity.getStartTime());
        po.setEndTime(entity.getEndTime());
        po.setQuantity(entity.getQuantity());
        po.setStatus(entity.getStatus());
        po.setCurrentStep(entity.getCurrentStep());
        po.setPriority(entity.getPriority());
        po.setApprovalStatus(entity.getApprovalStatus());
        po.setApprovalOpinion(entity.getApprovalOpinion());
        po.setApplyFormId(entity.getApplyFormId());
        po.setApplyFormVersion(entity.getApplyFormVersion());
        po.setApplyFormContent(entity.getApplyFormContent());
        po.setApplyData(entity.getApplyData());
        po.setDispatchMode(entity.getDispatchMode());
        po.setDispatchSource(entity.getDispatchSource());
        po.setDispatchStatus(entity.getDispatchStatus());
        po.setPayStatus(entity.getPayStatus());
        po.setPayAmount(entity.getPayAmount());
        po.setCheckinCode(entity.getCheckinCode());
        po.setCheckinTime(entity.getCheckinTime());
        po.setActualStartTime(entity.getActualStartTime());
        po.setActualEndTime(entity.getActualEndTime());
        po.setNoshowFlag(entity.getNoshowFlag());
        po.setCancelType(entity.getCancelType());
        po.setCancelReason(entity.getCancelReason());
        po.setRejectReason(entity.getRejectReason());
        po.setCancelTime(entity.getCancelTime());
        po.setCancelBy(entity.getCancelBy());
        po.setSlaFirstResponseDue(entity.getSlaFirstResponseDue());
        po.setSlaResolveDue(entity.getSlaResolveDue());
        po.setSlaWarned(entity.getSlaWarned());
        po.setSource(entity.getSource());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
