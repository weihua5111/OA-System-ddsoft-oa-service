package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.infrastructure.persistence.FePartnerRebateSettlementPO;

/**
 * FePartnerRebateSettlement 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：policy/base 同名直映（A.38 文本政策名 + 基数）。
 */
public final class FePartnerRebateSettlementConverter {

    private FePartnerRebateSettlementConverter() {
    }

    public static FePartnerRebateSettlement toDomain(FePartnerRebateSettlementPO po) {
        if (po == null) {
            return null;
        }
        FePartnerRebateSettlement entity = new FePartnerRebateSettlement();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setPolicy(po.getPolicy());
        entity.setPeriod(po.getPeriod());
        entity.setBase(po.getBase());
        entity.setRate(po.getRate());
        entity.setAmount(po.getAmount());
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

    public static FePartnerRebateSettlementPO toPO(FePartnerRebateSettlement entity) {
        if (entity == null) {
            return null;
        }
        FePartnerRebateSettlementPO po = new FePartnerRebateSettlementPO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setPolicy(entity.getPolicy());
        po.setPeriod(entity.getPeriod());
        po.setBase(entity.getBase());
        po.setRate(entity.getRate());
        po.setAmount(entity.getAmount());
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
