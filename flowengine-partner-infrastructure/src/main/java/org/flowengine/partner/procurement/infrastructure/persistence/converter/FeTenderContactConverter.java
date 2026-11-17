package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.procurement.domain.entity.FeTenderContact;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderContactPO;

/**
 * 门户联系信息实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：单行配置，全字段直映射。
 */
public final class FeTenderContactConverter {

    private FeTenderContactConverter() {
    }

    public static FeTenderContact toDomain(FeTenderContactPO po) {
        if (po == null) {
            return null;
        }
        FeTenderContact e = new FeTenderContact();
        e.setId(po.getId());
        e.setHotline(po.getHotline());
        e.setEmail(po.getEmail());
        e.setAddress(po.getAddress());
        e.setHours(po.getHours());
        e.setNote(po.getNote());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderContactPO toPO(FeTenderContact e) {
        if (e == null) {
            return null;
        }
        FeTenderContactPO po = new FeTenderContactPO();
        po.setId(e.getId());
        po.setHotline(e.getHotline());
        po.setEmail(e.getEmail());
        po.setAddress(e.getAddress());
        po.setHours(e.getHours());
        po.setNote(e.getNote());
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