package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderSupplierPO;

/**
 * 投标供应商实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：categories/qualifications JSON 透传；全字段直映射。
 */
public final class FeTenderSupplierConverter {

    private FeTenderSupplierConverter() {
    }

    public static FeTenderSupplier toDomain(FeTenderSupplierPO po) {
        if (po == null) {
            return null;
        }
        FeTenderSupplier e = new FeTenderSupplier();
        e.setId(po.getId());
        e.setName(po.getName());
        e.setShortName(po.getShortName());
        e.setCategories(po.getCategories());
        e.setQualifications(po.getQualifications());
        e.setGrade(po.getGrade());
        e.setCreditScore(po.getCreditScore());
        e.setBlacklisted(po.getBlacklisted());
        e.setContact(po.getContact());
        e.setOrgType(po.getOrgType());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderSupplierPO toPO(FeTenderSupplier e) {
        if (e == null) {
            return null;
        }
        FeTenderSupplierPO po = new FeTenderSupplierPO();
        po.setId(e.getId());
        po.setName(e.getName());
        po.setShortName(e.getShortName());
        po.setCategories(e.getCategories());
        po.setQualifications(e.getQualifications());
        po.setGrade(e.getGrade());
        po.setCreditScore(e.getCreditScore());
        po.setBlacklisted(e.getBlacklisted());
        po.setContact(e.getContact());
        po.setOrgType(e.getOrgType());
        po.setRemark(e.getRemark());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        return po;
    }
}