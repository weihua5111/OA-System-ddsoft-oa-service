package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmProductCategory;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductCategoryPO;

/**
 * 20261031-chenweihua
 * FeCrmProductCategory 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmProductCategoryConverter {

    private FeCrmProductCategoryConverter() {
    }

    public static FeCrmProductCategory toDomain(FeCrmProductCategoryPO po) {
        if (po == null) {
            return null;
        }
        FeCrmProductCategory entity = new FeCrmProductCategory();
        entity.setId(po.getId());
        entity.setCategoryNo(po.getCategoryNo());
        entity.setCategoryName(po.getCategoryName());
        entity.setParentId(po.getParentId());
        entity.setCategoryLevel(po.getCategoryLevel());
        entity.setSortOrder(po.getSortOrder());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmProductCategoryPO toPO(FeCrmProductCategory entity) {
        if (entity == null) {
            return null;
        }
        FeCrmProductCategoryPO po = new FeCrmProductCategoryPO();
        po.setId(entity.getId());
        po.setCategoryNo(entity.getCategoryNo());
        po.setCategoryName(entity.getCategoryName());
        po.setParentId(entity.getParentId());
        po.setCategoryLevel(entity.getCategoryLevel());
        po.setSortOrder(entity.getSortOrder());
        po.setRemark(entity.getRemark());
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
