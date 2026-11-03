package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductPO;

/**
 * 20261031-chenweihua
 * FeCrmProduct 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 */
public final class FeCrmProductConverter {

    private FeCrmProductConverter() {
    }

    public static FeCrmProduct toDomain(FeCrmProductPO po) {
        if (po == null) {
            return null;
        }
        FeCrmProduct entity = new FeCrmProduct();
        entity.setId(po.getId());
        entity.setProductNo(po.getProductNo());
        entity.setProductName(po.getProductName());
        entity.setCategoryId(po.getCategoryId());
        entity.setUnit(po.getUnit());
        entity.setStandardPrice(po.getStandardPrice());
        entity.setCostPrice(po.getCostPrice());
        entity.setSpec(po.getSpec());
        entity.setStatus(po.getStatus());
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

    public static FeCrmProductPO toPO(FeCrmProduct entity) {
        if (entity == null) {
            return null;
        }
        FeCrmProductPO po = new FeCrmProductPO();
        po.setId(entity.getId());
        po.setProductNo(entity.getProductNo());
        po.setProductName(entity.getProductName());
        po.setCategoryId(entity.getCategoryId());
        po.setUnit(entity.getUnit());
        po.setStandardPrice(entity.getStandardPrice());
        po.setCostPrice(entity.getCostPrice());
        po.setSpec(entity.getSpec());
        po.setStatus(entity.getStatus());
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
