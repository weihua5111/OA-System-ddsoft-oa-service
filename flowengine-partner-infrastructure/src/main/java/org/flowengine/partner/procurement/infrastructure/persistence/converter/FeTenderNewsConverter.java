package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderNews;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderNewsPO;

/**
 * 门户资讯实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：publishAt 日期粒度边界转换。
 */
public final class FeTenderNewsConverter {

    private FeTenderNewsConverter() {
    }

    public static FeTenderNews toDomain(FeTenderNewsPO po) {
        if (po == null) {
            return null;
        }
        FeTenderNews e = new FeTenderNews();
        e.setId(po.getId());
        e.setTitle(po.getTitle());
        e.setTag(po.getTag());
        e.setPublishAt(TenderConverterSupport.formatDate(po.getPublishAt()));
        e.setSummary(po.getSummary());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderNewsPO toPO(FeTenderNews e) {
        if (e == null) {
            return null;
        }
        FeTenderNewsPO po = new FeTenderNewsPO();
        po.setId(e.getId());
        po.setTitle(e.getTitle());
        po.setTag(e.getTag());
        po.setPublishAt(TenderConverterSupport.parseDate(e.getPublishAt(), "发布日期"));
        po.setSummary(e.getSummary());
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