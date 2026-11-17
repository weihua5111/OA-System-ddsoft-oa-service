package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.procurement.domain.entity.FeTenderHelp;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderHelpPO;

/**
 * 帮助中心实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：对外 desc ↔ DB 列 description（避 SQL 保留字）。
 */
public final class FeTenderHelpConverter {

    private FeTenderHelpConverter() {
    }

    public static FeTenderHelp toDomain(FeTenderHelpPO po) {
        if (po == null) {
            return null;
        }
        FeTenderHelp e = new FeTenderHelp();
        e.setId(po.getId());
        e.setLabel(po.getLabel());
        e.setDesc(po.getDescription());
        e.setLink(po.getLink());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderHelpPO toPO(FeTenderHelp e) {
        if (e == null) {
            return null;
        }
        FeTenderHelpPO po = new FeTenderHelpPO();
        po.setId(e.getId());
        po.setLabel(e.getLabel());
        po.setDescription(e.getDesc());
        po.setLink(e.getLink());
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