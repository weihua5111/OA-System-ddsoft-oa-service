package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.infrastructure.persistence.FeCrmTemplateCategoryPO;

/**
 * 20261102-chenweihua
 * FeCrmTemplateCategory 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmTemplateCategoryConverter {

    private FeCrmTemplateCategoryConverter() {
    }

    public static FeCrmTemplateCategory toDomain(FeCrmTemplateCategoryPO po) {
        if (po == null) {
            return null;
        }
        FeCrmTemplateCategory entity = new FeCrmTemplateCategory();
        entity.setId(po.getId());
        entity.setCategoryName(po.getCategoryName());
        entity.setCategoryType(po.getCategoryType());
        entity.setEnabled(po.getEnabled());
        entity.setRemark(po.getRemark());
        entity.setSortOrder(po.getSortOrder());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmTemplateCategoryPO toPO(FeCrmTemplateCategory entity) {
        if (entity == null) {
            return null;
        }
        FeCrmTemplateCategoryPO po = new FeCrmTemplateCategoryPO();
        po.setId(entity.getId());
        po.setCategoryName(entity.getCategoryName());
        po.setCategoryType(entity.getCategoryType());
        po.setEnabled(entity.getEnabled());
        po.setRemark(entity.getRemark());
        po.setSortOrder(entity.getSortOrder());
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
