package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.infrastructure.persistence.FePartnerJointOpportunityPO;

/**
 * FePartnerJointOpportunity 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：owner 业务负责人文本列与归属 ownerId 并存直映（A.48）。
 */
public final class FePartnerJointOpportunityConverter {

    private FePartnerJointOpportunityConverter() {
    }

    public static FePartnerJointOpportunity toDomain(FePartnerJointOpportunityPO po) {
        if (po == null) {
            return null;
        }
        FePartnerJointOpportunity entity = new FePartnerJointOpportunity();
        entity.setId(po.getId());
        entity.setPartner(po.getPartner());
        entity.setName(po.getName());
        entity.setStage(po.getStage());
        entity.setAmount(po.getAmount());
        entity.setOwner(po.getOwner());
        entity.setCrmOpp(po.getCrmOpp());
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

    public static FePartnerJointOpportunityPO toPO(FePartnerJointOpportunity entity) {
        if (entity == null) {
            return null;
        }
        FePartnerJointOpportunityPO po = new FePartnerJointOpportunityPO();
        po.setId(entity.getId());
        po.setPartner(entity.getPartner());
        po.setName(entity.getName());
        po.setStage(entity.getStage());
        po.setAmount(entity.getAmount());
        po.setOwner(entity.getOwner());
        po.setCrmOpp(entity.getCrmOpp());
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