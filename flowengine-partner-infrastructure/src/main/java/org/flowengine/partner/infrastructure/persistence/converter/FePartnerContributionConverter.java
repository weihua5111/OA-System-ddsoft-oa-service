package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerContribution;
import org.flowengine.partner.infrastructure.persistence.FePartnerContributionPO;

/**
 * 20261116-chenweihua
 * FePartnerContribution 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 只映射原始贡献字段；PartnerAnalytics 派生视图由服务层跨域合成，不经本转换器。
 * 附录 A.100.24 未列 version ⇒ 不映射 version；amount/grossProfit BigDecimal 透传。
 */
public final class FePartnerContributionConverter {

    private FePartnerContributionConverter() {
    }

    public static FePartnerContribution toDomain(FePartnerContributionPO po) {
        if (po == null) {
            return null;
        }
        FePartnerContribution entity = new FePartnerContribution();
        entity.setPartnerId(po.getPartnerId());
        entity.setAmount(po.getAmount());
        entity.setGrossProfit(po.getGrossProfit());
        entity.setLastOrderDays(po.getLastOrderDays());
        entity.setOrders(po.getOrders());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FePartnerContributionPO toPO(FePartnerContribution entity) {
        if (entity == null) {
            return null;
        }
        FePartnerContributionPO po = new FePartnerContributionPO();
        po.setPartnerId(entity.getPartnerId());
        po.setAmount(entity.getAmount());
        po.setGrossProfit(entity.getGrossProfit());
        po.setLastOrderDays(entity.getLastOrderDays());
        po.setOrders(entity.getOrders());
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