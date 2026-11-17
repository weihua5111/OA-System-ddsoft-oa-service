package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderFeedback;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderFeedbackPO;

/**
 * 投诉建议实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：at 带小时边界转换；contact/projectCode/reply 直映射。
 */
public final class FeTenderFeedbackConverter {

    private FeTenderFeedbackConverter() {
    }

    public static FeTenderFeedback toDomain(FeTenderFeedbackPO po) {
        if (po == null) {
            return null;
        }
        FeTenderFeedback e = new FeTenderFeedback();
        e.setId(po.getId());
        e.setKind(po.getKind());
        e.setTitle(po.getTitle());
        e.setContent(po.getContent());
        e.setContact(po.getContact());
        e.setProjectCode(po.getProjectCode());
        e.setAt(TenderConverterSupport.formatDateTime(po.getAt()));
        e.setStatus(po.getStatus());
        e.setReply(po.getReply());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderFeedbackPO toPO(FeTenderFeedback e) {
        if (e == null) {
            return null;
        }
        FeTenderFeedbackPO po = new FeTenderFeedbackPO();
        po.setId(e.getId());
        po.setKind(e.getKind());
        po.setTitle(e.getTitle());
        po.setContent(e.getContent());
        po.setContact(e.getContact());
        po.setProjectCode(e.getProjectCode());
        po.setAt(TenderConverterSupport.parseDateTime(e.getAt(), "提交时间"));
        po.setStatus(e.getStatus());
        po.setReply(e.getReply());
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