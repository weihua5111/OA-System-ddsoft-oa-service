package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.infrastructure.persistence.FeCrmLeadPO;

/**
 * FeCrmLead 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmLeadConverter {

    private FeCrmLeadConverter() {
    }

    public static FeCrmLead toDomain(FeCrmLeadPO po) {
        if (po == null) {
            return null;
        }
        FeCrmLead entity = new FeCrmLead();
        entity.setId(po.getId());
        entity.setLeadNo(po.getLeadNo());
        entity.setLeadName(po.getLeadName());
        entity.setCustomerName(po.getCustomerName());
        entity.setSource(po.getSource());
        entity.setStatus(po.getStatus());
        entity.setLevel(po.getLevel());
        entity.setContactName(po.getContactName());
        entity.setContactPhone(po.getContactPhone());
        entity.setContactEmail(po.getContactEmail());
        entity.setHonorific(po.getHonorific());
        entity.setRole(po.getRole());
        entity.setPosition(po.getPosition());
        entity.setTel(po.getTel());
        entity.setFax(po.getFax());
        entity.setWechat(po.getWechat());
        entity.setQq(po.getQq());
        entity.setIndustry(po.getIndustry());
        entity.setCity(po.getCity());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setIsPublic(po.getIsPublic());
        entity.setConvertedCustomerId(po.getConvertedCustomerId());
        entity.setConvertTime(po.getConvertTime());
        entity.setFollowupCount(po.getFollowupCount());
        entity.setLastFollowupTime(po.getLastFollowupTime());
        entity.setNextFollowupTime(po.getNextFollowupTime());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setIsTop(po.getIsTop());
        return entity;
    }

    public static FeCrmLeadPO toPO(FeCrmLead entity) {
        if (entity == null) {
            return null;
        }
        FeCrmLeadPO po = new FeCrmLeadPO();
        po.setId(entity.getId());
        po.setLeadNo(entity.getLeadNo());
        po.setLeadName(entity.getLeadName());
        po.setCustomerName(entity.getCustomerName());
        po.setSource(entity.getSource());
        po.setStatus(entity.getStatus());
        po.setLevel(entity.getLevel());
        po.setContactName(entity.getContactName());
        po.setContactPhone(entity.getContactPhone());
        po.setContactEmail(entity.getContactEmail());
        po.setHonorific(entity.getHonorific());
        po.setRole(entity.getRole());
        po.setPosition(entity.getPosition());
        po.setTel(entity.getTel());
        po.setFax(entity.getFax());
        po.setWechat(entity.getWechat());
        po.setQq(entity.getQq());
        po.setIndustry(entity.getIndustry());
        po.setCity(entity.getCity());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setIsPublic(entity.getIsPublic());
        po.setConvertedCustomerId(entity.getConvertedCustomerId());
        po.setConvertTime(entity.getConvertTime());
        po.setFollowupCount(entity.getFollowupCount());
        po.setLastFollowupTime(entity.getLastFollowupTime());
        po.setNextFollowupTime(entity.getNextFollowupTime());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setIsTop(entity.getIsTop());
        return po;
    }
}
