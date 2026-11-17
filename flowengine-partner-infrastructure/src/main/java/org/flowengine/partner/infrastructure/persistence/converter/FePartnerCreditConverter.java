package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.infrastructure.persistence.FePartnerCreditPO;

/**
 * FePartnerCredit 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：实体 limit ↔ PO creditLimit（credit_limit 列）；无日期列。
 */
public final class FePartnerCreditConverter {

    private FePartnerCreditConverter() {
    }

    public static FePartnerCredit toDomain(FePartnerCreditPO po) {
        if (po == null) {
            return null;
        }
        FePartnerCredit entity = new FePartnerCredit();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setDealer(po.getDealer());
        entity.setLimit(po.getCreditLimit());
        entity.setUsed(po.getUsed());
        entity.setTerms(po.getTerms());
        entity.setStatus(po.getStatus());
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

    public static FePartnerCreditPO toPO(FePartnerCredit entity) {
        if (entity == null) {
            return null;
        }
        FePartnerCreditPO po = new FePartnerCreditPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setDealer(entity.getDealer());
        po.setCreditLimit(entity.getLimit());
        po.setUsed(entity.getUsed());
        po.setTerms(entity.getTerms());
        po.setStatus(entity.getStatus());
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