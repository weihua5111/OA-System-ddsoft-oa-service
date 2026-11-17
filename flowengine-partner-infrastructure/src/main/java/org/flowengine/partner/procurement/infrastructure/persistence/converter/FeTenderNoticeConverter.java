package org.flowengine.partner.procurement.infrastructure.persistence.converter;

import org.flowengine.partner.infrastructure.persistence.converter.TenderConverterSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderNoticePO;

/**
 * 招标公告实体 ↔ PO 转换器（06 卷，手写）。20261117-chenweihua：publishAt/registerDeadline 带小时、publicityUntil 日期。
 */
public final class FeTenderNoticeConverter {

    private FeTenderNoticeConverter() {
    }

    public static FeTenderNotice toDomain(FeTenderNoticePO po) {
        if (po == null) {
            return null;
        }
        FeTenderNotice e = new FeTenderNotice();
        e.setId(po.getId());
        e.setProjectId(po.getProjectId());
        e.setLotId(po.getLotId());
        e.setType(po.getType());
        e.setTitle(po.getTitle());
        e.setBody(po.getBody());
        e.setPublishAt(TenderConverterSupport.formatDateTime(po.getPublishAt()));
        e.setPublicityUntil(TenderConverterSupport.formatDate(po.getPublicityUntil()));
        e.setRegisterDeadline(TenderConverterSupport.formatDateTime(po.getRegisterDeadline()));
        e.setStatus(po.getStatus());
        e.setScope(po.getScope());
        e.setAttachments(po.getAttachments());
        e.setRelatedNoticeId(po.getRelatedNoticeId());
        e.setRemark(po.getRemark());
        e.setDelFlag(po.getDelFlag());
        e.setTenantId(po.getTenantId());
        e.setCreateBy(po.getCreateBy());
        e.setCreateTime(po.getCreateTime());
        e.setUpdateBy(po.getUpdateBy());
        e.setUpdateTime(po.getUpdateTime());
        return e;
    }

    public static FeTenderNoticePO toPO(FeTenderNotice e) {
        if (e == null) {
            return null;
        }
        FeTenderNoticePO po = new FeTenderNoticePO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setLotId(e.getLotId());
        po.setType(e.getType());
        po.setTitle(e.getTitle());
        po.setBody(e.getBody());
        po.setPublishAt(TenderConverterSupport.parseDateTime(e.getPublishAt(), "发布时间"));
        po.setPublicityUntil(TenderConverterSupport.parseDate(e.getPublicityUntil(), "公示截止"));
        po.setRegisterDeadline(TenderConverterSupport.parseDateTime(e.getRegisterDeadline(), "报名截止"));
        po.setStatus(e.getStatus());
        po.setScope(e.getScope());
        po.setAttachments(e.getAttachments());
        po.setRelatedNoticeId(e.getRelatedNoticeId());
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