package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaUsagePO;

/**
 * FePartnerQuotaUsage 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：只追加流水，无 remark/归属列；occurAt 为文本列直映。
 */
public final class FePartnerQuotaUsageConverter {

    private FePartnerQuotaUsageConverter() {
    }

    public static FePartnerQuotaUsage toDomain(FePartnerQuotaUsagePO po) {
        if (po == null) {
            return null;
        }
        FePartnerQuotaUsage entity = new FePartnerQuotaUsage();
        entity.setId(po.getId());
        entity.setQuotaId(po.getQuotaId());
        entity.setType(po.getType());
        entity.setAmount(po.getAmount());
        entity.setOrderNo(po.getOrderNo());
        entity.setOperator(po.getOperator());
        entity.setOccurAt(po.getOccurAt());
        entity.setReason(po.getReason());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerQuotaUsagePO toPO(FePartnerQuotaUsage entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQuotaUsagePO po = new FePartnerQuotaUsagePO();
        po.setId(entity.getId());
        po.setQuotaId(entity.getQuotaId());
        po.setType(entity.getType());
        po.setAmount(entity.getAmount());
        po.setOrderNo(entity.getOrderNo());
        po.setOperator(entity.getOperator());
        po.setOccurAt(entity.getOccurAt());
        po.setReason(entity.getReason());
        po.setVersion(entity.getVersion());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
