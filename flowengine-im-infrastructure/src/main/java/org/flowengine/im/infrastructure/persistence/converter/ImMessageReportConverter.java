package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImMessageReport;
import org.flowengine.im.infrastructure.persistence.po.ImMessageReportPO;

/**
 * ImMessageReport 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImMessageReportConverter {

    private ImMessageReportConverter() {
    }

    public static ImMessageReport toDomain(ImMessageReportPO po) {
        if (po == null) {
            return null;
        }
        ImMessageReport domain = new ImMessageReport();
        domain.setId(po.getId());
        domain.setMsgId(po.getMsgId());
        domain.setSessionId(po.getSessionId());
        domain.setReporterId(po.getReporterId());
        domain.setTargetUserId(po.getTargetUserId());
        domain.setReason(po.getReason());
        domain.setDescription(po.getDescription());
        domain.setStatus(po.getStatus());
        domain.setCreateTime(po.getCreateTime());
        domain.setTenantId(po.getTenantId());
        return domain;
    }

    public static ImMessageReportPO toPO(ImMessageReport domain) {
        if (domain == null) {
            return null;
        }
        ImMessageReportPO po = new ImMessageReportPO();
        po.setId(domain.getId());
        po.setMsgId(domain.getMsgId());
        po.setSessionId(domain.getSessionId());
        po.setReporterId(domain.getReporterId());
        po.setTargetUserId(domain.getTargetUserId());
        po.setReason(domain.getReason());
        po.setDescription(domain.getDescription());
        po.setStatus(domain.getStatus());
        po.setCreateTime(domain.getCreateTime());
        po.setTenantId(domain.getTenantId());
        return po;
    }
}
