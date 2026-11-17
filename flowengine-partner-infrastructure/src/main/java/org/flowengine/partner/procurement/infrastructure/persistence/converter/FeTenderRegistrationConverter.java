package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderRegistrationPO;

/**
 * 投标报名实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：appliedAt 带小时边界转换；documents JSON 透传。
 */
public final class FeTenderRegistrationConverter {

    private FeTenderRegistrationConverter() {
    }

    public static FeTenderRegistration toDomain(FeTenderRegistrationPO po) {
        if (po == null) {
            return null;
        }
        FeTenderRegistration e = new FeTenderRegistration();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setSupplierId(po.getSupplierId());
        e.setAppliedAt(TenderConverterSupport.formatDateTime(po.getAppliedAt()));
        e.setStatus(po.getStatus());
        e.setChannel(po.getChannel());
        e.setQualifyResult(po.getQualifyResult());
        e.setRejectReason(po.getRejectReason());
        e.setDocuments(po.getDocuments());
        e.setDepositId(po.getDepositId());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderRegistrationPO toPO(FeTenderRegistration e) {
        if (e == null) {
            return null;
        }
        FeTenderRegistrationPO po = new FeTenderRegistrationPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setSupplierId(e.getSupplierId());
        po.setAppliedAt(TenderConverterSupport.parseDateTime(e.getAppliedAt(), "报名时间"));
        po.setStatus(e.getStatus());
        po.setChannel(e.getChannel());
        po.setQualifyResult(e.getQualifyResult());
        po.setRejectReason(e.getRejectReason());
        po.setDocuments(e.getDocuments());
        po.setDepositId(e.getDepositId());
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