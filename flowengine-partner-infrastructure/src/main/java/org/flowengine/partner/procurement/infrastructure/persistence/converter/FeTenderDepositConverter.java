package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderDepositPO;

/**
 * 投标保证金实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：各 At 带小时边界转换；interest numeric(18,4) 透传。
 */
public final class FeTenderDepositConverter {

    private FeTenderDepositConverter() {
    }

    public static FeTenderDeposit toDomain(FeTenderDepositPO po) {
        if (po == null) {
            return null;
        }
        FeTenderDeposit e = new FeTenderDeposit();
        e.setId(po.getId());
        e.setRegistrationId(po.getRegistrationId());
        e.setMethod(po.getMethod());
        e.setAmount(po.getAmount());
        e.setCapRatio(po.getCapRatio());
        e.setPaidAt(TenderConverterSupport.formatDateTime(po.getPaidAt()));
        e.setVerifiedAt(TenderConverterSupport.formatDateTime(po.getVerifiedAt()));
        e.setRefundDueAt(TenderConverterSupport.formatDateTime(po.getRefundDueAt()));
        e.setRefundedAt(TenderConverterSupport.formatDateTime(po.getRefundedAt()));
        e.setInterest(po.getInterest());
        e.setStatus(po.getStatus());
        e.setForfeitReason(po.getForfeitReason());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderDepositPO toPO(FeTenderDeposit e) {
        if (e == null) {
            return null;
        }
        FeTenderDepositPO po = new FeTenderDepositPO();
        po.setId(e.getId());
        po.setRegistrationId(e.getRegistrationId());
        po.setMethod(e.getMethod());
        po.setAmount(e.getAmount());
        po.setCapRatio(e.getCapRatio());
        po.setPaidAt(TenderConverterSupport.parseDateTime(e.getPaidAt(), "缴纳时间"));
        po.setVerifiedAt(TenderConverterSupport.parseDateTime(e.getVerifiedAt(), "核验时间"));
        po.setRefundDueAt(TenderConverterSupport.parseDateTime(e.getRefundDueAt(), "应退时间"));
        po.setRefundedAt(TenderConverterSupport.parseDateTime(e.getRefundedAt(), "退还时间"));
        po.setInterest(e.getInterest());
        po.setStatus(e.getStatus());
        po.setForfeitReason(e.getForfeitReason());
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