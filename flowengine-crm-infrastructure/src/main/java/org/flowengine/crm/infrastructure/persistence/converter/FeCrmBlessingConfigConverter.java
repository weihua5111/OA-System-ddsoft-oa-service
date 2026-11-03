package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmBlessingConfig;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingConfigPO;

/**
 * 20261102-chenweihua
 * FeCrmBlessingConfig 领域实体 ↔ 持久化对象转换器。
 */
public final class FeCrmBlessingConfigConverter {

    private FeCrmBlessingConfigConverter() {
    }

    public static FeCrmBlessingConfig toDomain(FeCrmBlessingConfigPO po) {
        if (po == null) {
            return null;
        }
        FeCrmBlessingConfig entity = new FeCrmBlessingConfig();
        entity.setId(po.getId());
        entity.setConfigKind(po.getConfigKind());
        entity.setScopeType(po.getScopeType());
        entity.setCustomerFilters(po.getCustomerFilters());
        entity.setContactMode(po.getContactMode());
        entity.setSmsEnabled(po.getSmsEnabled());
        entity.setSmsContent(po.getSmsContent());
        entity.setEmailEnabled(po.getEmailEnabled());
        entity.setSenderEmail(po.getSenderEmail());
        entity.setEmailTitle(po.getEmailTitle());
        entity.setEmailContent(po.getEmailContent());
        entity.setSendTime(po.getSendTime());
        entity.setEnabled(po.getEnabled());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmBlessingConfigPO toPO(FeCrmBlessingConfig entity) {
        if (entity == null) {
            return null;
        }
        FeCrmBlessingConfigPO po = new FeCrmBlessingConfigPO();
        po.setId(entity.getId());
        po.setConfigKind(entity.getConfigKind());
        po.setScopeType(entity.getScopeType());
        po.setCustomerFilters(entity.getCustomerFilters());
        po.setContactMode(entity.getContactMode());
        po.setSmsEnabled(entity.getSmsEnabled());
        po.setSmsContent(entity.getSmsContent());
        po.setEmailEnabled(entity.getEmailEnabled());
        po.setSenderEmail(entity.getSenderEmail());
        po.setEmailTitle(entity.getEmailTitle());
        po.setEmailContent(entity.getEmailContent());
        po.setSendTime(entity.getSendTime());
        po.setEnabled(entity.getEnabled());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
