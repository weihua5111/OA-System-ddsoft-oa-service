package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerQuotaChangeLog;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaChangeLogPO;

/**
 * FePartnerQuotaChangeLog 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：只追加留痕，无 remark/归属列；occurAt 为文本列直映。
 */
public final class FePartnerQuotaChangeLogConverter {

    private FePartnerQuotaChangeLogConverter() {
    }

    public static FePartnerQuotaChangeLog toDomain(FePartnerQuotaChangeLogPO po) {
        if (po == null) {
            return null;
        }
        FePartnerQuotaChangeLog entity = new FePartnerQuotaChangeLog();
        entity.setId(po.getId());
        entity.setQuotaId(po.getQuotaId());
        entity.setChangeType(po.getChangeType());
        entity.setFromLimit(po.getFromLimit());
        entity.setToLimit(po.getToLimit());
        entity.setReason(po.getReason());
        entity.setOperator(po.getOperator());
        entity.setOccurAt(po.getOccurAt());
        entity.setVersion(po.getVersion());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerQuotaChangeLogPO toPO(FePartnerQuotaChangeLog entity) {
        if (entity == null) {
            return null;
        }
        FePartnerQuotaChangeLogPO po = new FePartnerQuotaChangeLogPO();
        po.setId(entity.getId());
        po.setQuotaId(entity.getQuotaId());
        po.setChangeType(entity.getChangeType());
        po.setFromLimit(entity.getFromLimit());
        po.setToLimit(entity.getToLimit());
        po.setReason(entity.getReason());
        po.setOperator(entity.getOperator());
        po.setOccurAt(entity.getOccurAt());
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
