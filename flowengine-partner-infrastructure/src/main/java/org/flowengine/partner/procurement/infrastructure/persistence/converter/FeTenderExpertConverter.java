package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderExpertPO;

/**
 * 评标专家实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：avoidHistory JSON 透传；drawCount 直映射。
 */
public final class FeTenderExpertConverter {

    private FeTenderExpertConverter() {
    }

    public static FeTenderExpert toDomain(FeTenderExpertPO po) {
        if (po == null) {
            return null;
        }
        FeTenderExpert e = new FeTenderExpert();
        e.setId(po.getId());
        e.setName(po.getName());
        e.setOrg(po.getOrg());
        e.setMajor(po.getMajor());
        e.setTitle(po.getTitle());
        e.setStatus(po.getStatus());
        e.setDrawCount(po.getDrawCount());
        e.setAvoidHistory(po.getAvoidHistory());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderExpertPO toPO(FeTenderExpert e) {
        if (e == null) {
            return null;
        }
        FeTenderExpertPO po = new FeTenderExpertPO();
        po.setId(e.getId());
        po.setName(e.getName());
        po.setOrg(e.getOrg());
        po.setMajor(e.getMajor());
        po.setTitle(e.getTitle());
        po.setStatus(e.getStatus());
        po.setDrawCount(e.getDrawCount());
        po.setAvoidHistory(e.getAvoidHistory());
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