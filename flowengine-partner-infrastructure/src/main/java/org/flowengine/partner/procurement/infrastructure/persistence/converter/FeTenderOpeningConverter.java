package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderOpeningPO;

/**
 * 开标记录实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：openedAt 带小时；records/disqualified JSON 透传。
 */
public final class FeTenderOpeningConverter {

    private FeTenderOpeningConverter() {
    }

    public static FeTenderOpening toDomain(FeTenderOpeningPO po) {
        if (po == null) {
            return null;
        }
        FeTenderOpening e = new FeTenderOpening();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setOpenedAt(TenderConverterSupport.formatDateTime(po.getOpenedAt()));
        e.setHost(po.getHost());
        e.setRecords(po.getRecords());
        e.setDisqualified(po.getDisqualified());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderOpeningPO toPO(FeTenderOpening e) {
        if (e == null) {
            return null;
        }
        FeTenderOpeningPO po = new FeTenderOpeningPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setOpenedAt(TenderConverterSupport.parseDateTime(e.getOpenedAt(), "开标时间"));
        po.setHost(e.getHost());
        po.setRecords(e.getRecords());
        po.setDisqualified(e.getDisqualified());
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