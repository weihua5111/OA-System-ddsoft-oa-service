package org.flowengine.partner.infrastructure.persistence.converter;

import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.infrastructure.persistence.FePartnerStockReportPO;

/**
 * FePartnerStockReport 领域实体 ↔ 持久化对象转换器（手写，不引 MapStruct）。
 * 20261116-chenweihua：无日期列，两侧同形直传。
 */
public final class FePartnerStockReportConverter {

    private FePartnerStockReportConverter() {
    }

    public static FePartnerStockReport toDomain(FePartnerStockReportPO po) {
        if (po == null) {
            return null;
        }
        FePartnerStockReport entity = new FePartnerStockReport();
        entity.setId(po.getId());
        entity.setDealer(po.getDealer());
        entity.setPeriod(po.getPeriod());
        entity.setStock(po.getStock());
        entity.setSlowMoving(po.getSlowMoving());
        entity.setHealth(po.getHealth());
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

    public static FePartnerStockReportPO toPO(FePartnerStockReport entity) {
        if (entity == null) {
            return null;
        }
        FePartnerStockReportPO po = new FePartnerStockReportPO();
        po.setId(entity.getId());
        po.setDealer(entity.getDealer());
        po.setPeriod(entity.getPeriod());
        po.setStock(entity.getStock());
        po.setSlowMoving(entity.getSlowMoving());
        po.setHealth(entity.getHealth());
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