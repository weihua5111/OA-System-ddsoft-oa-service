package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.infrastructure.persistence.FePartnerStockSnapshotPO;

/**
 * FePartnerStockSnapshot 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：实体 value ↔ PO stockValue（stock_value 列，避 SQL 关键字）。
 */
public final class FePartnerStockSnapshotConverter {

    private FePartnerStockSnapshotConverter() {
    }

    public static FePartnerStockSnapshot toDomain(FePartnerStockSnapshotPO po) {
        if (po == null) {
            return null;
        }
        FePartnerStockSnapshot entity = new FePartnerStockSnapshot();
        entity.setId(po.getId());
        entity.setPartnerId(po.getPartnerId());
        entity.setPeriod(po.getPeriod());
        entity.setSku(po.getSku());
        entity.setProduct(po.getProduct());
        entity.setQty(po.getQty());
        entity.setValue(po.getStockValue());
        entity.setAgedDays(po.getAgedDays());
        entity.setChannelLevel(po.getChannelLevel());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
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

    public static FePartnerStockSnapshotPO toPO(FePartnerStockSnapshot entity) {
        if (entity == null) {
            return null;
        }
        FePartnerStockSnapshotPO po = new FePartnerStockSnapshotPO();
        po.setId(entity.getId());
        po.setPartnerId(entity.getPartnerId());
        po.setPeriod(entity.getPeriod());
        po.setSku(entity.getSku());
        po.setProduct(entity.getProduct());
        po.setQty(entity.getQty());
        po.setStockValue(entity.getValue());
        po.setAgedDays(entity.getAgedDays());
        po.setChannelLevel(entity.getChannelLevel());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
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
