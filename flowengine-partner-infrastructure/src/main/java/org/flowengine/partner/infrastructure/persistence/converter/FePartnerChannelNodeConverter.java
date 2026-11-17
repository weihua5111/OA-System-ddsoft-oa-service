package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.infrastructure.persistence.FePartnerChannelNodePO;

/**
 * FePartnerChannelNode 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：children 展示结构不映射（应用层组装）。
 */
public final class FePartnerChannelNodeConverter {

    private FePartnerChannelNodeConverter() {
    }

    public static FePartnerChannelNode toDomain(FePartnerChannelNodePO po) {
        if (po == null) {
            return null;
        }
        FePartnerChannelNode entity = new FePartnerChannelNode();
        entity.setId(po.getId());
        entity.setParentId(po.getParentId());
        entity.setName(po.getName());
        entity.setLevel(po.getLevel());
        entity.setRegion(po.getRegion());
        entity.setAmount(po.getAmount());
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

    public static FePartnerChannelNodePO toPO(FePartnerChannelNode entity) {
        if (entity == null) {
            return null;
        }
        FePartnerChannelNodePO po = new FePartnerChannelNodePO();
        po.setId(entity.getId());
        po.setParentId(entity.getParentId());
        po.setName(entity.getName());
        po.setLevel(entity.getLevel());
        po.setRegion(entity.getRegion());
        po.setAmount(entity.getAmount());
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