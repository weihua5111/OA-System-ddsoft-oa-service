package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmSmsTemplate;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTemplatePO;

/**
 * 20261102-chenweihua
 * FeCrmSmsTemplate 领域实体 ↔ 持久化对象转换器。
 */
public final class FeCrmSmsTemplateConverter {

    private FeCrmSmsTemplateConverter() {
    }

    public static FeCrmSmsTemplate toDomain(FeCrmSmsTemplatePO po) {
        if (po == null) {
            return null;
        }
        FeCrmSmsTemplate entity = new FeCrmSmsTemplate();
        entity.setId(po.getId());
        entity.setTemplateContent(po.getTemplateContent());
        entity.setCategoryId(po.getCategoryId());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmSmsTemplatePO toPO(FeCrmSmsTemplate entity) {
        if (entity == null) {
            return null;
        }
        FeCrmSmsTemplatePO po = new FeCrmSmsTemplatePO();
        po.setId(entity.getId());
        po.setTemplateContent(entity.getTemplateContent());
        po.setCategoryId(entity.getCategoryId());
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
