package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderBidPO;

/**
 * 投标文件实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：encryptedAt/submittedAt 带小时；version 乐观锁透传。
 */
public final class FeTenderBidConverter {

    private FeTenderBidConverter() {
    }

    public static FeTenderBid toDomain(FeTenderBidPO po) {
        if (po == null) {
            return null;
        }
        FeTenderBid e = new FeTenderBid();
        e.setId(po.getId());
        e.setRegistrationId(po.getRegistrationId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setSupplierId(po.getSupplierId());
        e.setTechFile(po.getTechFile());
        e.setBizFile(po.getBizFile());
        e.setEncryptedAt(TenderConverterSupport.formatDateTime(po.getEncryptedAt()));
        e.setSubmittedAt(TenderConverterSupport.formatDateTime(po.getSubmittedAt()));
        e.setVersion(po.getVersion());
        e.setStatus(po.getStatus());
        e.setQuoteAmount(po.getQuoteAmount());
        e.setClarifications(po.getClarifications());
        e.setRejectReason(po.getRejectReason());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderBidPO toPO(FeTenderBid e) {
        if (e == null) {
            return null;
        }
        FeTenderBidPO po = new FeTenderBidPO();
        po.setId(e.getId());
        po.setRegistrationId(e.getRegistrationId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setSupplierId(e.getSupplierId());
        po.setTechFile(e.getTechFile());
        po.setBizFile(e.getBizFile());
        po.setEncryptedAt(TenderConverterSupport.parseDateTime(e.getEncryptedAt(), "加密时间"));
        po.setSubmittedAt(TenderConverterSupport.parseDateTime(e.getSubmittedAt(), "递交时间"));
        po.setVersion(e.getVersion());
        po.setStatus(e.getStatus());
        po.setQuoteAmount(e.getQuoteAmount());
        po.setClarifications(e.getClarifications());
        po.setRejectReason(e.getRejectReason());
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