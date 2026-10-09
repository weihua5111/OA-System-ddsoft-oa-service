package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServicePO;

/**
 * 20261009-chenweihua
 * FeRsvService 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvServiceConverter {

    private FeRsvServiceConverter() {
    }

    public static FeRsvService toDomain(FeRsvServicePO po) {
        if (po == null) {
            return null;
        }
        FeRsvService entity = new FeRsvService();
        entity.setId(po.getId());
        entity.setSceneId(po.getSceneId());
        entity.setParentId(po.getParentId());
        entity.setCategoryPath(po.getCategoryPath());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setSubTitle(po.getSubTitle());
        entity.setServiceType(po.getServiceType());
        entity.setCover(po.getCover());
        entity.setSummary(po.getSummary());
        entity.setContent(po.getContent());
        entity.setSlotModel(po.getSlotModel());
        entity.setDurationMin(po.getDurationMin());
        entity.setBufferMin(po.getBufferMin());
        entity.setSlotIntervalMin(po.getSlotIntervalMin());
        entity.setCapacity(po.getCapacity());
        entity.setPlaceType(po.getPlaceType());
        entity.setAddress(po.getAddress());
        entity.setFormApplyId(po.getFormApplyId());
        entity.setFormServiceId(po.getFormServiceId());
        entity.setFormReviewId(po.getFormReviewId());
        entity.setNeedAccept(po.getNeedAccept());
        entity.setNeedDispatch(po.getNeedDispatch());
        entity.setNeedProviderConfirm(po.getNeedProviderConfirm());
        entity.setNeedApplicantConfirm(po.getNeedApplicantConfirm());
        entity.setNeedServiceForm(po.getNeedServiceForm());
        entity.setNeedStart(po.getNeedStart());
        entity.setNeedFinish(po.getNeedFinish());
        entity.setNeedResultConfirm(po.getNeedResultConfirm());
        entity.setNeedReview(po.getNeedReview());
        entity.setDispatchMode(po.getDispatchMode());
        entity.setFlowTemplateId(po.getFlowTemplateId());
        entity.setVisibleScope(po.getVisibleScope());
        entity.setNeedApproval(po.getNeedApproval());
        entity.setBizForm(po.getBizForm());
        entity.setPortalId(po.getPortalId());
        entity.setDataScope(po.getDataScope());
        entity.setHostCanModify(po.getHostCanModify());
        entity.setRefundRule(po.getRefundRule());
        entity.setPayAmount(po.getPayAmount());
        entity.setCredentialType(po.getCredentialType());
        entity.setStatus(po.getStatus());
        entity.setVersion(po.getVersion());
        entity.setSort(po.getSort());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvServicePO toPO(FeRsvService entity) {
        if (entity == null) {
            return null;
        }
        FeRsvServicePO po = new FeRsvServicePO();
        po.setId(entity.getId());
        po.setSceneId(entity.getSceneId());
        po.setParentId(entity.getParentId());
        po.setCategoryPath(entity.getCategoryPath());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setSubTitle(entity.getSubTitle());
        po.setServiceType(entity.getServiceType());
        po.setCover(entity.getCover());
        po.setSummary(entity.getSummary());
        po.setContent(entity.getContent());
        po.setSlotModel(entity.getSlotModel());
        po.setDurationMin(entity.getDurationMin());
        po.setBufferMin(entity.getBufferMin());
        po.setSlotIntervalMin(entity.getSlotIntervalMin());
        po.setCapacity(entity.getCapacity());
        po.setPlaceType(entity.getPlaceType());
        po.setAddress(entity.getAddress());
        po.setFormApplyId(entity.getFormApplyId());
        po.setFormServiceId(entity.getFormServiceId());
        po.setFormReviewId(entity.getFormReviewId());
        po.setNeedAccept(entity.getNeedAccept());
        po.setNeedDispatch(entity.getNeedDispatch());
        po.setNeedProviderConfirm(entity.getNeedProviderConfirm());
        po.setNeedApplicantConfirm(entity.getNeedApplicantConfirm());
        po.setNeedServiceForm(entity.getNeedServiceForm());
        po.setNeedStart(entity.getNeedStart());
        po.setNeedFinish(entity.getNeedFinish());
        po.setNeedResultConfirm(entity.getNeedResultConfirm());
        po.setNeedReview(entity.getNeedReview());
        po.setDispatchMode(entity.getDispatchMode());
        po.setFlowTemplateId(entity.getFlowTemplateId());
        po.setVisibleScope(entity.getVisibleScope());
        po.setNeedApproval(entity.getNeedApproval());
        po.setBizForm(entity.getBizForm());
        po.setPortalId(entity.getPortalId());
        po.setDataScope(entity.getDataScope());
        po.setHostCanModify(entity.getHostCanModify());
        po.setRefundRule(entity.getRefundRule());
        po.setPayAmount(entity.getPayAmount());
        po.setCredentialType(entity.getCredentialType());
        po.setStatus(entity.getStatus());
        po.setVersion(entity.getVersion());
        po.setSort(entity.getSort());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
