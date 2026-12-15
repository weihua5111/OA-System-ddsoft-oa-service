package org.flowengine.im.infrastructure.persistence.converter;

import org.flowengine.im.domain.model.entity.ImGroupAnnouncementRead;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementReadPO;

/**
 * ImGroupAnnouncementRead 领域实体 ↔ 持久化对象转换器（M4 im I1 批：字段差分=0）。
 */
public final class ImGroupAnnouncementReadConverter {

    private ImGroupAnnouncementReadConverter() {
    }

    public static ImGroupAnnouncementRead toDomain(ImGroupAnnouncementReadPO po) {
        if (po == null) {
            return null;
        }
        ImGroupAnnouncementRead domain = new ImGroupAnnouncementRead();
        domain.setId(po.getId());
        domain.setAnnouncementId(po.getAnnouncementId());
        domain.setGroupId(po.getGroupId());
        domain.setUserId(po.getUserId());
        domain.setReadTime(po.getReadTime());
        domain.setTenantId(po.getTenantId());
        return domain;
    }

    public static ImGroupAnnouncementReadPO toPO(ImGroupAnnouncementRead domain) {
        if (domain == null) {
            return null;
        }
        ImGroupAnnouncementReadPO po = new ImGroupAnnouncementReadPO();
        po.setId(domain.getId());
        po.setAnnouncementId(domain.getAnnouncementId());
        po.setGroupId(domain.getGroupId());
        po.setUserId(domain.getUserId());
        po.setReadTime(domain.getReadTime());
        po.setTenantId(domain.getTenantId());
        return po;
    }
}
