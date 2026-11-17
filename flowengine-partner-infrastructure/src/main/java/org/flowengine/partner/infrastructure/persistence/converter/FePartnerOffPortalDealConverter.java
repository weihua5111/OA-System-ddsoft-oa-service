package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.infrastructure.persistence.FePartnerOffPortalDealPO;

/**
 * FePartnerOffPortalDeal 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：submittedAt 为 varchar(10) 文本列，直映不转 LocalDate。
 */
public final class FePartnerOffPortalDealConverter {

    private FePartnerOffPortalDealConverter() {
    }

    public static FePartnerOffPortalDeal toDomain(FePartnerOffPortalDealPO po) {
        if (po == null) {
            return null;
        }
        FePartnerOffPortalDeal entity = new FePartnerOffPortalDeal();
        entity.setId(po.getId());
        entity.setPartnerName(po.getPartnerName());
        entity.setPartnerId(po.getPartnerId());
        entity.setContact(po.getContact());
        entity.setCustomer(po.getCustomer());
        entity.setOpportunityId(po.getOpportunityId());
        entity.setAmount(po.getAmount());
        entity.setSource(po.getSource());
        entity.setSubmittedAt(po.getSubmittedAt());
        entity.setStatus(po.getStatus());
        entity.setAttributionType(po.getAttributionType());
        entity.setAttributionPercent(po.getAttributionPercent());
        entity.setToken(po.getToken());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setVersion(po.getVersion());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerOffPortalDealPO toPO(FePartnerOffPortalDeal entity) {
        if (entity == null) {
            return null;
        }
        FePartnerOffPortalDealPO po = new FePartnerOffPortalDealPO();
        po.setId(entity.getId());
        po.setPartnerName(entity.getPartnerName());
        po.setPartnerId(entity.getPartnerId());
        po.setContact(entity.getContact());
        po.setCustomer(entity.getCustomer());
        po.setOpportunityId(entity.getOpportunityId());
        po.setAmount(entity.getAmount());
        po.setSource(entity.getSource());
        po.setSubmittedAt(entity.getSubmittedAt());
        po.setStatus(entity.getStatus());
        po.setAttributionType(entity.getAttributionType());
        po.setAttributionPercent(entity.getAttributionPercent());
        po.setToken(entity.getToken());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setVersion(entity.getVersion());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
