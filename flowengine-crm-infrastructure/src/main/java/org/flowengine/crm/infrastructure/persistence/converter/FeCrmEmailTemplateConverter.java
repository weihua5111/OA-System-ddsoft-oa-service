package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmEmailTemplate;
import org.flowengine.crm.infrastructure.persistence.FeCrmEmailTemplatePO;

/**
 * 20261102-chenweihua
 * FeCrmEmailTemplate 领域实体 ↔ 持久化对象转换器。
 */
public final class FeCrmEmailTemplateConverter {

    private FeCrmEmailTemplateConverter() {
    }

    public static FeCrmEmailTemplate toDomain(FeCrmEmailTemplatePO po) {
        if (po == null) {
            return null;
        }
        FeCrmEmailTemplate entity = new FeCrmEmailTemplate();
        entity.setId(po.getId());
        entity.setTemplateTitle(po.getTemplateTitle());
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

    public static FeCrmEmailTemplatePO toPO(FeCrmEmailTemplate entity) {
        if (entity == null) {
            return null;
        }
        FeCrmEmailTemplatePO po = new FeCrmEmailTemplatePO();
        po.setId(entity.getId());
        po.setTemplateTitle(entity.getTemplateTitle());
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
