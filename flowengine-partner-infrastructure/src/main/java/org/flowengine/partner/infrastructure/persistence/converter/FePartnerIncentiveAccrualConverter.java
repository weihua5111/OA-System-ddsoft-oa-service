package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentiveAccrualPO;

/**
 * FePartnerIncentiveAccrual 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：calcTime 为 varchar(10) 文本列，直映不转 LocalDate。
 */
public final class FePartnerIncentiveAccrualConverter {

    private FePartnerIncentiveAccrualConverter() {
    }

    public static FePartnerIncentiveAccrual toDomain(FePartnerIncentiveAccrualPO po) {
        if (po == null) {
            return null;
        }
        FePartnerIncentiveAccrual entity = new FePartnerIncentiveAccrual();
        entity.setId(po.getId());
        entity.setPolicyId(po.getPolicyId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setBaseAmount(po.getBaseAmount());
        entity.setAccrualAmount(po.getAccrualAmount());
        entity.setPayoutStatus(po.getPayoutStatus());
        entity.setPayoutType(po.getPayoutType());
        entity.setCalcTime(po.getCalcTime());
        entity.setHitNote(po.getHitNote());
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

    public static FePartnerIncentiveAccrualPO toPO(FePartnerIncentiveAccrual entity) {
        if (entity == null) {
            return null;
        }
        FePartnerIncentiveAccrualPO po = new FePartnerIncentiveAccrualPO();
        po.setId(entity.getId());
        po.setPolicyId(entity.getPolicyId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setBaseAmount(entity.getBaseAmount());
        po.setAccrualAmount(entity.getAccrualAmount());
        po.setPayoutStatus(entity.getPayoutStatus());
        po.setPayoutType(entity.getPayoutType());
        po.setCalcTime(entity.getCalcTime());
        po.setHitNote(entity.getHitNote());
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
