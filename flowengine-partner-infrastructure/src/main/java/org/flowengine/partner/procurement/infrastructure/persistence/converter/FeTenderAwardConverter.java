package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderAwardPO;

/**
 * 定标与公示实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：approvedAt 带小时、公示起止日期；
 * handover 类型化子对象 ↔ JSON text（null 安全）；objections JSON 透传。
 */
public final class FeTenderAwardConverter {

    private FeTenderAwardConverter() {
    }

    public static FeTenderAward toDomain(FeTenderAwardPO po) {
        if (po == null) {
            return null;
        }
        FeTenderAward e = new FeTenderAward();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setWinnerId(po.getWinnerId());
        e.setSupplierName(po.getSupplierName());
        e.setAwardAmount(po.getAwardAmount());
        e.setApprovedBy(po.getApprovedBy());
        e.setApprovedAt(TenderConverterSupport.formatDateTime(po.getApprovedAt()));
        e.setNoticeId(po.getNoticeId());
        e.setPublicityStart(TenderConverterSupport.formatDate(po.getPublicityStart()));
        e.setPublicityEnd(TenderConverterSupport.formatDate(po.getPublicityEnd()));
        e.setStatus(po.getStatus());
        e.setObjections(po.getObjections());
        e.setHandover(TenderConverterSupport.handoverFromJson(po.getHandover()));
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderAwardPO toPO(FeTenderAward e) {
        if (e == null) {
            return null;
        }
        FeTenderAwardPO po = new FeTenderAwardPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setWinnerId(e.getWinnerId());
        po.setSupplierName(e.getSupplierName());
        po.setAwardAmount(e.getAwardAmount());
        po.setApprovedBy(e.getApprovedBy());
        po.setApprovedAt(TenderConverterSupport.parseDateTime(e.getApprovedAt(), "批准时间"));
        po.setNoticeId(e.getNoticeId());
        po.setPublicityStart(TenderConverterSupport.parseDate(e.getPublicityStart(), "公示开始"));
        po.setPublicityEnd(TenderConverterSupport.parseDate(e.getPublicityEnd(), "公示结束"));
        po.setStatus(e.getStatus());
        po.setObjections(e.getObjections());
        po.setHandover(TenderConverterSupport.handoverToJson(e.getHandover()));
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