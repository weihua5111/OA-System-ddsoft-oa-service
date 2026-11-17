package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderDocument;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderDocumentPO;

/**
 * 制度文件实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：effective 日期粒度边界转换。
 */
public final class FeTenderDocumentConverter {

    private FeTenderDocumentConverter() {
    }

    public static FeTenderDocument toDomain(FeTenderDocumentPO po) {
        if (po == null) {
            return null;
        }
        FeTenderDocument e = new FeTenderDocument();
        e.setId(po.getId());
        e.setNo(po.getNo());
        e.setName(po.getName());
        e.setScope(po.getScope());
        e.setEffective(TenderConverterSupport.formatDate(po.getEffective()));
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderDocumentPO toPO(FeTenderDocument e) {
        if (e == null) {
            return null;
        }
        FeTenderDocumentPO po = new FeTenderDocumentPO();
        po.setId(e.getId());
        po.setNo(e.getNo());
        po.setName(e.getName());
        po.setScope(e.getScope());
        po.setEffective(TenderConverterSupport.parseDate(e.getEffective(), "生效日期"));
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