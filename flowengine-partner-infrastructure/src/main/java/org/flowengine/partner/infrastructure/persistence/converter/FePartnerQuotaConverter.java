package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaPO;

/**
 * FePartnerQuota 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：实体 updatedBy/updatedAt ↔ PO bizUpdatedBy/bizUpdatedAt（业务列与审计列分离）。
 */
public final class FePartnerQuotaConverter {

    private FePartnerQuotaConverter() {
    }

    public static FePartnerQuota toDomain(FePartnerQuotaPO po) {
        if (po == null) {
            return null;
        }
        FePartnerQuota entity = new FePartnerQuota();
        entity.setId(po.getId());
        entity.setQuotaNo(po.getQuotaNo());
        entity.setPartnerId(po.getPartnerId());
        entity.setRegion(po.getRegion());
        entity.setLine(po.getLine());
        entity.setPeriod(po.getPeriod());
        entity.setLimitAmount(po.getLimitAmount());
        entity.setUsedAmount(po.getUsedAmount());
        entity.setStatus(po.getStatus());
        entity.setUpdatedBy(po.getBizUpdatedBy());
        entity.setUpdatedAt(po.getBizUpdatedAt());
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

    public static FePartnerQuotaPO toPO(FePartnerQuota entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQuotaPO po = new FePartnerQuotaPO();
        po.setId(entity.getId());
        po.setQuotaNo(entity.getQuotaNo());
        po.setPartnerId(entity.getPartnerId());
        po.setRegion(entity.getRegion());
        po.setLine(entity.getLine());
        po.setPeriod(entity.getPeriod());
        po.setLimitAmount(entity.getLimitAmount());
        po.setUsedAmount(entity.getUsedAmount());
        po.setStatus(entity.getStatus());
        po.setBizUpdatedBy(entity.getUpdatedBy());
        po.setBizUpdatedAt(entity.getUpdatedAt());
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
