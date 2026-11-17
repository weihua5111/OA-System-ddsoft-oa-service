package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.infrastructure.persistence.FePartnerSellOutPO;

/**
 * FePartnerSellOut 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列，两侧同形直传。
 */
public final class FePartnerSellOutConverter {

    private FePartnerSellOutConverter() {
    }

    public static FePartnerSellOut toDomain(FePartnerSellOutPO po) {
        if (po == null) {
            return null;
        }
        FePartnerSellOut entity = new FePartnerSellOut();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setPeriod(po.getPeriod());
        entity.setSku(po.getSku());
        entity.setSold(po.getSold());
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

    public static FePartnerSellOutPO toPO(FePartnerSellOut entity) {
        if (entity == null) {
            return null;
        }
        FePartnerSellOutPO po = new FePartnerSellOutPO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setPeriod(entity.getPeriod());
        po.setSku(entity.getSku());
        po.setSold(entity.getSold());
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